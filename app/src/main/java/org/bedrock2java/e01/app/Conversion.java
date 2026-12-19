package org.bedrock2java.e01.app;

import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import static org.bedrock2java.e01.Ports.*;
import static org.bedrock2java.e01.app.Boundaries.*;

/** One in-process application path. Only the CLI entrypoint terminates the JVM. */
final class Conversion {
    static final String USAGE = "Uso: bedrock2java convert --input DIR --output NUEVO [--mode strict|permissive] [--offline]";
    private final Host host;
    private final Receipt receipt;
    private final ReportSink reports;
    private final PrintStream err;

    Conversion(Host host, Receipt receipt, ReportSink reports, PrintStream err) {
        this.host = host; this.receipt = receipt; this.reports = reports; this.err = err;
    }

    int run(List<String> args, Analyzer analyzer, Backend backend) {
        if (Command.help(args)) { err.println(USAGE); return 0; }
        final Command cmd;
        try { cmd = Command.parse(args); }
        catch (IllegalArgumentException invalid) { err.println(USAGE); return 64; }
        if (analyzer == null || backend == null) return diagnostic("PROVIDER-001", 1, cmd.offline());
        try {
            checkCancellation();
            try (Session session = host.open(cmd.input(), cmd.output())) {
                return convert(cmd, analyzer, backend, session);
            }
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
            return diagnostic("CANCELLED", 130, cmd.offline());
        } catch (IOException | RuntimeException failure) {
            return diagnostic(code(failure), 1, cmd.offline());
        }
    }

    private int convert(Command command, Analyzer analyzer, Backend backend, Session session)
            throws InterruptedException {
        Mode mode = command.mode();
        RunReport.Phase phase = RunReport.Phase.ANALYSIS;
        List<Finding> findings = List.of();
        List<Evidence> evidence = List.of();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            var snapshot = session.snapshot(deadline);
            var result = analyze(analyzer, snapshot, mode, deadline);
            validate(result, mode);
            findings = result.findings();
            evidence = List.of(Evidence.ANALYZED);
            if (result instanceof Rejected) {
                var code = findings.stream().filter(Conversion::error).findFirst().orElseThrow().code();
                return stopped(session, command, "REJECTED", findings, evidence, code, 2, phase);
            }
            checkCancellation();
            var plan = ((Ready) result).plan();
            phase = RunReport.Phase.BUILD;
            var workspace = session.workspace(command.offline());
            var outcome = backend.build(plan, workspace);
            checkCancellation();
            if (outcome instanceof Failed failed) {
                if (failed.generated()) evidence = List.of(Evidence.ANALYZED, Evidence.GENERATED);
                var all = new java.util.ArrayList<>(findings);
                all.add(new Finding(safeCode(failed.code()), Severity.ERROR, plan.item().id(), "", "",
                        Fidelity.INVALID, failed.reason(), "No se publicó.", "Detener la conversión.", failed.remedy()));
                return stopped(session, command, "FAILED", all, evidence, failed.code(), 1, phase);
            }
            phase = RunReport.Phase.VERIFICATION;
            if (!(outcome instanceof Built built)) throw new Failure("JAR-001");
            receipt.verify(plan, built, workspace, session);
            String status = findings.stream().anyMatch(Conversion::loss) ? "PARTIAL" : "SUCCESS";
            var report = new RunReport(status, mode, List.of(Evidence.ANALYZED, Evidence.GENERATED, Evidence.COMPILED),
                    findings, built.versions(), built.hashes(), built.jar(), "", command.offline());
            checkCancellation();
            reports.write(workspace.root(), report);
            checkCancellation();
            session.publish();
            err.println("Bedrock2Java: " + status + ". Informe: report.html; datos: report.json; registro: conversion.log.");
            return 0;
        } catch (InterruptedException cancelled) {
            // No final tree may be visible. Keep the interrupt set for the caller.
            Thread.currentThread().interrupt();
            return stopped(session, command, "FAILED", findings, evidence, "CANCELLED", 130, phase);
        } catch (IOException | RuntimeException failure) {
            if (Thread.currentThread().isInterrupted() || failure instanceof java.io.InterruptedIOException) {
                Thread.currentThread().interrupt();
                return stopped(session, command, "FAILED", findings, evidence, "CANCELLED", 130, phase);
            }
            return stopped(session, command, "FAILED", findings, evidence, code(failure), 1, phase);
        }
    }

    private static void validate(Analysis result, Mode mode) throws Failure {
        if (result == null || result.findings() == null || result.findings().size() > 512)
            throw new Failure("ANALYSIS-001");
        for (Finding f : result.findings()) {
            if (!FindingCodes.accepts(f))
                throw new Failure("ANALYSIS-001");
        }
        if (result instanceof Rejected && result.findings().stream().noneMatch(Conversion::error))
            throw new Failure("ANALYSIS-001");
        if (result instanceof Ready ready && (ready.plan() == null || ready.plan().item() == null ||
                ready.findings().stream().anyMatch(f -> error(f) || loss(f) && !(mode == Mode.PERMISSIVE
                        && f.code().equals("LOSS-001") && f.severity() == Severity.WARNING
                        && f.fidelity() == Fidelity.PARTIAL && "/minecraft:item/components/minecraft:glint".equals(f.property())))))
            throw new Failure("ANALYSIS-001");
        if (result instanceof Ready ready) {
            var plan = ready.plan();
            if (plan.schema() != 1 || plan.pack() == null || plan.pack().getMostSignificantBits() == 0
                    && plan.pack().getLeastSignificantBits() == 0 ||
                    !("b2j_" + plan.pack().toString().replace("-", "")).equals(plan.modId())
                    || plan.item().id() == null || !plan.item().id().matches("[a-z][a-z0-9_]{0,47}:[a-z][a-z0-9_]{0,47}")
                    || Set.of("minecraft", "fabric", "java").contains(plan.item().id().split(":")[0])
                    || plan.origin() == null || plan.item().name() == null || plan.item().name().isBlank()
                    || plan.item().stack() < 1 || plan.item().stack() > 64 || plan.png() == null
                    || plan.pngSha256() == null || !plan.pngSha256().matches("[a-f0-9]{64}"))
                throw new Failure("PLAN-001");
            var named = new java.util.HashSet<String>();
            var traces = new java.util.HashSet<String>();
            for (var f : ready.findings()) {
                if (f.item() == null || !f.item().equals(plan.item().id()) || f.source() == null ||
                        f.property() == null || !f.property().startsWith("/")) throw new Failure("ANALYSIS-001");
                boolean origin = f.source().equals(plan.origin().itemSource());
                if (loss(f) && !origin || FindingCodes.namedExact(f.code()) && (!origin || !named.add(f.code())))
                    throw new Failure("ANALYSIS-001");
                if (origin) traces.add(f.property());
            }
            if (!FindingCodes.hasAllProperties(traces)) throw new Failure("ANALYSIS-001");
        }
    }

    private static boolean error(Finding f) { return f.severity() == Severity.ERROR || f.severity() == Severity.FATAL; }
    private static boolean loss(Finding f) { return f.fidelity() != Fidelity.EXACT && f.fidelity() != Fidelity.EQUIVALENT; }
    private static void checkCancellation() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
    }

    private static Analysis analyze(Analyzer analyzer, Snapshot snapshot, Mode mode, long deadline)
            throws IOException, InterruptedException {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) throw new Failure("LIMIT-001");
        var task = new FutureTask<>(() -> analyzer.analyze(snapshot, mode));
        Thread.ofVirtual().name("bedrock2java-analysis").start(task);
        try {
            return task.get(remaining, TimeUnit.NANOSECONDS);
        } catch (TimeoutException timeout) {
            throw new Failure("LIMIT-001");
        } catch (ExecutionException failure) {
            // Preserve test assertion failures; malformed provider results are not success.
            if (failure.getCause() instanceof AssertionError assertion) throw assertion;
            throw new Failure("ANALYSIS-001");
        } finally { task.cancel(true); }
    }

    private int stopped(Session s, Command cmd, String status, List<Finding> findings,
                        List<Evidence> evidence, String code, int exit, RunReport.Phase phase) {
        String safe = safeCode(code);
        try {
            var directory = s.failureDirectory();
            reports.write(directory, new RunReport(status, cmd.mode(), evidence, findings, Map.of(), Map.of(), null, safe, cmd.offline(), phase));
            String name = directory.getFileName().toString();
            if (name.matches("[.]b2j-failure-[a-f0-9-]{36}"))
                err.println("Informe privado junto al destino solicitado: " + name + "/report.html");
        }
        catch (IOException | RuntimeException reportUnavailable) { err.println("Informe privado no disponible."); }
        err.println("Bedrock2Java: " + safe + ". " + ReportPage.advice(safe, phase.name(), cmd.offline()));
        return exit;
    }
    private static String safeCode(String code) {
        return FindingCodes.diagnostic(code);
    }
    private static String code(Exception exception) { return exception instanceof Failure f ? safeCode(f.code()) :
            exception instanceof org.bedrock2java.e01.host.HostFailure h ? safeCode(h.code()) : "IO-001"; }
    private int diagnostic(String code, int exit, boolean offline) {
        String safe=safeCode(code);
        err.println("Bedrock2Java: " + safe + ". " + ReportPage.advice(safe, "", offline));
        return exit;
    }
}

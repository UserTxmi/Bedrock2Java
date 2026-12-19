package org.bedrock2java.e01.app;

import java.util.List;
import java.util.Map;
import org.bedrock2java.e01.Ports.*;

/** Data passed to the privacy-preserving renderer, not a serialization format of its own. */
record RunReport(String status, Mode mode, List<Evidence> evidence, List<Finding> findings,
                 Map<String,String> versions, Map<String,String> hashes, String jar, String code, boolean offline, Phase phase) {
    enum Phase { ANALYSIS, BUILD, VERIFICATION }
    RunReport(String status, Mode mode, List<Evidence> evidence, List<Finding> findings,
              Map<String,String> versions, Map<String,String> hashes, String jar, String code, boolean offline) {
        this(status, mode, evidence, findings, versions, hashes, jar, code, offline, null);
    }
    RunReport(String status, Mode mode, List<Evidence> evidence, List<Finding> findings,
              Map<String,String> versions, Map<String,String> hashes, String jar, String code) {
        this(status, mode, evidence, findings, versions, hashes, jar, code, false);
    }
    RunReport {
        findings = List.copyOf(findings);
        evidence = List.copyOf(evidence);
        versions = Map.copyOf(versions);
        hashes = Map.copyOf(hashes);
    }
}

# Safety boundaries

Treat add-ons as untrusted data. Bound nested archive depth, file counts, decompressed bytes and processing time. Reject traversal, absolute paths, ambiguous entries and escaping links. Keep temporary work isolated and protect existing destinations. Never execute input scripts or adopt input build scripts. Use trusted templates, scoped credentials and verified dependencies. Escape user content in reports.

Keep secrets, private packs, local paths containing identities and raw machine dumps out of commits, logs and public artifacts. Report sensitive findings privately to the owner. Avoid public reproductions containing sensitive inputs. Redact credentials and recheck staged files before push.

# Portable handoff

The authoritative documents, backlog and Windows scripts live at the [workspace root](../../README.md). The [exporter](../tools/export_snapshot.py) collects them at export time and checks the current APK, source ZIP and report against the versioned release manifest. See [release instructions](../../DEVELOPMENT.md).

Run Copy-to-P.ps1 only from the root of a verified extracted snapshot containing SHA256SUMS.txt. Specify an existing directory with -DestinationRoot. It copies to a separate folder there and refuses to overwrite an existing target. The private signing key stays outside the snapshot.

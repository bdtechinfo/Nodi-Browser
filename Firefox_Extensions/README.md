# NodiDM Firefox 0.55

This is the shared extension source. Run python Firefox_Extensions/package.py from the repository root to package Firefox and regenerate Chrome and Edge. Preserve the Firefox ID nodidm-addon@bdtechinfo.github.io. Earlier self-distributed builds may have a different ID. Avoid enabling two copies at once.

GitHub hosts a source ZIP only. Extract it, open about:debugging#/runtime/this-firefox and select manifest.json with Load Temporary Add-on. Reload after restarting. A permanent Firefox or Android installation requires a compatible Mozilla-signed build. The owner handles submission.

Use a normal tab and grant site access. On Windows, start NodiDM first. On Android allow external app links and install Nodi Browser. [Privacy](../PRIVACY.md)

The primary AMO submission ZIP is at the top of the Firefox-AMO directory. The alternative restricted-site profile is in Backup-only/. Neither archive is a signed XPI.

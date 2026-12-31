# Privacy and user guide · Android 0.69 · Windows 0.61 · Extensions 0.55

| Product | Download | What it does |
|---|---|---|
| **Android** | [Latest Android APK](https://github.com/bdtechinfo/Nodi-Browser/releases/latest) | Browse on Android 10+, manage tabs and save supported media. |
| **Windows** | [Latest Windows Setup EXE](https://github.com/bdtechinfo/Nodi-Browser/releases?q=windows-v) | Queue files, resume supported transfers and merge compatible tracks. |
| **Firefox** | [Latest Firefox Extension](https://github.com/bdtechinfo/Nodi-Browser/releases?q=firefox-v) | Send media to Windows or, with a compatible signed add-on, to Android. |
| **Chrome** | [Latest Chrome Extension](https://github.com/bdtechinfo/Nodi-Browser/releases?q=chrome-v) | Choose a video on the page and send it to NodiDM on Windows. |
| **Edge** | [Latest Edge Extension](https://github.com/bdtechinfo/Nodi-Browser/releases?q=edge-v) | Use the local download queue from Microsoft Edge. |

## Install and connect

Install the APK on Android or run Setup as a normal Windows user after exiting any earlier version. Open Connect.html in the installation directory. In Chrome or Edge enable Developer mode on the extensions page. Choose Load unpacked and select the browser folder containing manifest.json. Keep that folder in place. Firefox Desktop accepts the extracted manifest temporarily through about:debugging. Permanent installation and Android require a compatible Mozilla-signed add-on.

## Download a file

Play media you are allowed to save in a normal window. Choose the download arrow and a quality. Keep NodiDM open on Windows. On Android allow the link to open in Nodi Browser. Some sites require their own login. Protected streams are unsupported.

## Local data

Android can retain tabs, history, bookmarks, site storage, cookies, notes, settings and download URLs. URLs may include tokens. Use Clear browsing data, history controls and the download list to remove records. Delete saved files separately. Private tabs are excluded from cloud backups. Private browsing does not conceal your IP from websites.

## Account and restore

Login is optional. In Android Settings open Account & Cloud. Register or sign in, then choose backup before switching phones. On another device sign in with the same account and choose Restore. Firebase Authentication handles login. Firebase Realtime Database stores the backup under your account. It can include bookmarks and folders, history and timestamps, recently closed links, Watch later, notes and selected settings. Restore can merge saved links and change preferences. Downloaded files are excluded. Signing out does not erase a cloud backup.

## Windows profile

NodiDM saves settings and queue records locally. The account file uses Windows data protection. A configured Firebase installation sends credentials to Firebase Authentication. Local Profile mode stays on the PC. Signing in does not synchronize the download queue or transfer files between devices.

## Browser access

Site access, scripting, active-tab access and response headers help identify candidate URLs, formats and sizes. Opening the quality menu can send media and page addresses and the referrer to NodiDM at 127.0.0.1 ports 17891–17893. A download request also sends file details and format choice. Android uses a nodidm link with the address and title. The companion and media tools may contact the source site. Extensions are excluded from private windows.

## Ad Shield and network settings

Filtering checks local host rules. Manual list refresh contacts pgl.yoyo.org. Require VPN checks the default Android network for intercepted requests and managed transfers. It is not a device firewall. Use Android always-on VPN and Block connections without VPN where supported for device-wide coverage. WebView proxies do not cover every native request. The optional IP test contacts Cloudflare at 1.1.1.1. Selected proxy and DNS providers can process connection data.

## Updates and providers

GitHub receives update checks and downloads. Automatic checks can be disabled in Settings. Android requires approval to install a GitHub update. Windows verifies the signed archive. Websites, Firebase, Google, GitHub and extension stores have their own policies. Network requests can disclose the IP address and request metadata.

## Retention and support

Remove the extension to revoke site access. Clear records before sharing a device. Uninstalling does not erase all downloaded files or remote backups. [Request account or backup deletion](docs/account-deletion.md). Background downloads can continue after closing the browser. Manage them in Settings → Downloads. Play builds do not check GitHub for app updates. Never post passwords, personal addresses or tokens publicly.

[Project support](https://github.com/bdtechinfo/Nodi-Browser/issues) · [Setup instructions](README.md#connect-your-browser)

## Recent shortcuts

Use Add under Recent shortcuts to save a name and web address. Long-press a tile to pin or unpin it. Pins stay first as you browse. The row suggests up to eight sites from history, excluding paths and queries. Clearing history removes suggestions. Saved shortcuts stay on this device until removed.

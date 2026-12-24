# Nodi Browser 0.17 · implementation notes

See [the project map](../../START-HERE.md) and [test results](../../TESTS-0.17.md). The other files here document reference material and historical observations.

Android 10+ Java, system WebView. Each tab owns a WebView. SharedPreferences stores URLs, preferences and task metadata in app-private storage without cloud backup. Transfers runs up to three jobs by default in a dataSync foreground service. Transfer checks validators and ranges before appending private partial files. Completed files are copied to MediaStore Downloads using pending rows and the actual stored filename is read back. Android process death leaves unfinished jobs paused. No remote account, ad SDK, VPN, or cloud service. Reference recordings are not bundled.

The transfer engine supports validated HLS byte ranges and finite playlist archives. Automatic session restoration follows the user’s restore preference and age limit. A separate process isolates private browsing. Settings and downloads use shared list components. Device testing remains open.

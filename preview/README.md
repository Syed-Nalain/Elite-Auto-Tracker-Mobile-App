# Local WebView preview

Run `node preview/server.cjs` from the Manager project, then open
http://localhost:8090/__preview.

This development preview displays the existing Traccar dashboard at
http://localhost:8082 in a phone-width frame. HTTP requests and live WebSocket
connections are proxied to that server. Browser navigation to `/register` falls
back to the dashboard's index when the backend returns 404, preserving the SPA
route in the browser.

This does not compile or run Flutter. It previews the web content Manager shows;
Dart, native notifications, biometrics, secure storage, and native downloads are
not exercised. Dashboard changes must be built or served by the local Traccar
web project before they appear. Refresh the preview after updating the dashboard.

The preview listens on loopback only and makes no changes to AWS or the database.

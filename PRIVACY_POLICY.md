# LinkLoad Privacy Policy

Effective date: 2026-12-28

LinkLoad is built to be privacy-first.

## Data We Collect
LinkLoad collects **no personal data**, requires **no account or login**, contains **no advertisements**, and includes **no analytics or tracking SDKs**.

## Local Storage
- Your download history, queue state, and app preferences are stored strictly on your device using Android Room and DataStore.
- Downloaded direct media files are saved using Android `MediaStore` so they remain accessible offline.
- You can clear your history at any time from **Settings → Clear download history**.

## Network Requests
- LinkLoad only contacts the URLs you explicitly submit or share.
- Requests are sent directly from your device to the destination server — never through third-party proxies or LinkLoad servers.
- LinkLoad validates URLs and redirects to allow only safe `http://` and `https://` destinations and blocks local/private network addresses to reduce SSRF risk.

## Clipboard Access
LinkLoad **never** reads the clipboard in the background. It reads the clipboard only after you explicitly tap the **Paste** button on the Home screen.

## Credentials & Social Media Accounts
LinkLoad never asks for, collects, or stores social-media passwords, session tokens, or authentication cookies.

## Contact / Source Transparency
All behavior can be audited directly in the open project source code.

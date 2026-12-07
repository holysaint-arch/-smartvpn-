# Smart VPN (Stage 1)

An Android VPN app that keeps several servers in one list and picks the one that works on your current network.

**Stage 1 supports:** VLESS (incl. Reality / Vision), VMess, Trojan, Shadowsocks, Hysteria2 - all through the sing-box engine.
**Coming in later stages:** OpenVPN (.ovpn files) and Cisco AnyConnect.

## How to get the APK (no coding, no Android Studio)

GitHub builds the app for you on its own servers.

1. Sign in to github.com and click **New repository**. Name it `smartvpn`, choose **Public**, click **Create repository**.
2. Unzip the project on your PC. On the empty repository page click **uploading an existing file**.
3. Open the unzipped folder and drag **everything inside it** (the `app` folder, the `.github` folder, `build.gradle.kts`, and the other files) into the browser. Wait for the upload, then click **Commit changes**.
4. Click the **Actions** tab. A run called **Build APK** should start by itself. It takes 10-15 minutes.
   - If the Actions tab shows nothing: click **Add file > Create new file**, type `.github/workflows/build.yml` as the name (the slashes create the folders), paste the contents of `.github/workflows/build.yml` from the zip, and commit.
5. When the run has a green check, open it. Under **Artifacts** download **SmartVPN-apk**. Unzip it to get `app-debug.apk`.
6. Send the APK to your phone and install it (Android will ask you to allow installing from this source).

**If the run shows a red X:** open the run, click the step with the red X, and copy the last 40 lines of the log into the chat with Claude. That is how bugs get fixed, since the app could not be test-run before you got it.

## Using the app

1. Tap **Add** and paste your server links (one per line) or a subscription URL.
2. Tap **Smart Connect**. The app tries your servers one by one. For each it starts the tunnel and sends a small test request; the first server that really carries traffic wins.
3. It remembers which server worked on which network (a given Wi-Fi router, or a mobile operator) and tries that one first next time.
4. If the connection stops working later, it switches to another server by itself.
5. **Use only this** on a server connects with just that server.
6. **Log** shows what happened. **Copy log** is useful when you report a problem.

## Setting up the servers (Xray / VLESS)

On a VPS, the easiest way to get VLESS links is the **3x-ui** panel. Create an inbound with **VLESS + TCP + Reality** (the default Reality preset) and copy its link. Do not use the **xhttp / splithttp** transport, sing-box does not support it.

## Notes

- Links with the `tuic://`, `ssr://` or `wireguard://` schemes are skipped for now.
- The app itself (test requests, subscription downloads) bypasses the VPN on purpose.
- OpenVPN servers you already bought will work in Stage 2.

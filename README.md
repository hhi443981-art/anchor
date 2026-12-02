# Anchor

[English](README.md) | [繁體中文](README.zh-Hant.md)

Anchor is a personal habit-support app. You keep a list of websites that tend to pull you in. When you reach one of them, Anchor comes forward with a short, calm pause.

On Android, that pause can come forward over the browser. On iPhone, Safari blocks the listed sites, and the pause stays inside Anchor. See [iPhone (iOS)](#iphone-ios).

Anchor is not a medical device and it does not provide treatment.

The list, the goal, and the day count stay on the phone. Anchor does not upload them.

## Open the project

1. Install a current Android Studio with Android SDK 35.
2. Choose **File → Open** and select this folder.
3. Let Gradle sync. If it asks for the SDK location, point it at your Android SDK.

You need JDK 17 or newer. Android Studio's bundled JDK is enough.

## Build a debug APK

In Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

From the project folder:

```bash
./gradlew assembleDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. Debug builds are signed with the automatic debug key, so a phone can install them.

Unit tests:

```bash
./gradlew testDebugUnitTest
```

## Install it

On the phone, enable Developer options if you are using USB, or allow the browser or files app to install unknown apps if you are copying the APK over.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The launcher name is **Anchor**.

The application id is `com.developer.anchor`. If an older build with a different application id is already installed, this build installs as a new app beside it. It does not replace that older install, and it does not carry over that install's list, goal, or day count.

## Language

In **Settings**, choose **English** or **繁體中文**. Anchor saves that choice on the phone and uses it for the words in the app, including the pause. The choice stays even when the phone's system language is different. Before a choice is saved, Anchor follows the phone when that language is Traditional Chinese, and uses English otherwise.

The first time it opens, name the goal. That calendar day is day 1. In English the sentence is "This is day N of {goal}." In 繁體中文 it is 「{goal}」的第 N 天。

## What has to be turned on

Anchor uses two Android mechanisms, because neither one covers every phone and browser by itself.

### 1. Browser access (accessibility service)

This is what lets Anchor notice an address in the browser and come forward, including when Chrome is using its own encrypted DNS.

Anchor reads the address bar of known browsers only. It does not read the page, and it does not look at other apps. The system shows that description when you enable the service.

On Android 13 and newer, a sideloaded app cannot turn on an accessibility service until restricted settings are allowed:

1. Open Anchor and tap **App info**, or go to **Settings → Apps → Anchor**.
2. Tap the menu (⋮) and choose **Allow restricted settings**. Confirm with your lock screen if asked.
3. Go to **Settings → Accessibility → Anchor** and turn it on. Anchor's **Accessibility** button opens that screen.

Some phones hide the service under **Installed apps** or **Downloaded apps** on the Accessibility screen.

### 2. Appear over other apps

Android does not let a background app open a window on its own. **Display over other apps** is the documented exception: once you grant it, Anchor is allowed to open the pause on top of the browser.

When that permission is missing, Anchor opens this screen for you:

**Settings → Apps → Special app access → Display over other apps → Anchor.**

You can decline, or turn it off later. Anchor does not open that screen again until the next time you open the app. If it stays off, the home screen says the pause will not appear. Listed sites can still be blocked. **Allow** opens the same screen again. When the permission is on, the notice goes away and the pause can appear.

### 3. DNS filter (local VPN)

Turn **Protection** on in Anchor and accept the system VPN prompt. Android then shows a VPN icon. That is expected.

This is a local `VpnService`, not a remote VPN. The tunnel's own addresses are `10.1.10.2` and `fd00:1:10::2`. Android is told to resolve through `10.1.10.1` and `fd00:1:10::1`, and those are the only routes. The interface address and the DNS address are different because a packet sent to the tun's own address is delivered locally and never reaches Anchor. Ordinary lookups are answered on the phone, whether they arrive as IPv4 or IPv6, and whether they use UDP or TCP port 53:

- A listed domain, including subdomains such as `m.reddit.com` and `old.reddit.com`, gets "no such name," so the site does not resolve. That lookup also opens the pause.
- A name with no ending, such as `abc`, gets the same answer for every ending and its subdomains (`abc.com`, `abc.ws`, `www.abc.com`, `m.abc.ws`). There is no list of known endings. `abcdef.com` and `something.abc` are not blocked by that name. `reddit.com` still does not cover `reddit.ai`.
- Every other lookup is forwarded to 1.1.1.1, then 8.8.8.8. If 1.1.1.1 times out or returns SERVFAIL or another unusable reply, Anchor asks 8.8.8.8.
- Other traffic stays on the normal network. Both address families stay allowed, so IPv6 still uses that network when the tunnel has no IPv6 address. If the filter stops, the phone uses its normal connection again. This is a local filter, and it does not send your traffic to a server.

If a phone rejects the IPv6 address, Anchor still answers IPv4, and IPv6 keeps using the normal network. That fallback has not been tried on a device in this environment. What still needs a phone: protection on, a site that is not on the list loads, a listed site shows the pause and does not load, WhatsApp still sends, and turning protection off, after the confirmation, restores browsing and starts day 1. Also check a network where 1.1.1.1 does not answer.

Two honest limits:

- **Private DNS must be Off.** Go to **Settings → Network & internet → Private DNS → Off**. If Private DNS is Automatic or set to a provider, Android may encrypt DNS and skip the filter. Browser access still works.
- **A browser's own secure DNS can bypass the filter.** In Chrome that is **Settings → Privacy and security → Use secure DNS → Off**. If you leave it on, the page may still load, because Anchor does not intercept encrypted DNS and does not upload traffic anywhere. With browser access enabled, Anchor can still see the address bar, open the pause, and try to leave that page. See "Yes and No" for what that attempt can and cannot do.

Anchor can run only if no other VPN is connected. A raw IP address in the address bar is not a domain, so the DNS filter does not catch it.

The ongoing notification ("Anchor is on") is required by Android while the filter runs. You can also set **Settings → Network & internet → VPN → Anchor → Always-on** if you want Android to keep the filter up. If the phone stops Anchor in the background, set **Settings → Apps → Anchor → Battery → Unrestricted**.

### 4. Notifications

Allow notifications so Anchor can still reach you if the pause screen cannot open. On Android 14 and newer, **full-screen notifications** for Anchor are an optional extra in **Settings → Apps → Special app access**. The pause itself depends on "Appear over other apps," not on the full-screen notification.

### After a reboot

If protection was on and you already accepted the VPN prompt, Anchor starts the DNS filter again from the boot broadcast, including on phones that send a quick-boot event. The home switch follows the filter that is actually running. It shows off until that start succeeds.

On Android 12 and newer the system can refuse a background start (`ForegroundServiceStartNotAllowedException` on some versions, including 15). Anchor does not swallow that and pretend protection is on. It posts **Turn Anchor’s filter back on**. Opening Anchor starts the filter again, because an open app is allowed to start it. The day count is not changed.

**Settings → Network & internet → VPN → Anchor → Always-on** is the path Android itself restores after a reboot, and it does not depend on that broadcast. If the phone stops Anchor in the background, set **Settings → Apps → Anchor → Battery → Unrestricted**.

This restart path was not run on a phone here. What still needs a device: a real reboot on Android 12 and on Android 15, with protection already on, both with and without Always-on VPN. Confirm the filter is answering DNS without opening Anchor, and that a refused start shows the notification and recovers when Anchor is opened.

## Day count

Day 1 is the calendar day you name the goal, in the phone's time zone. The next calendar day is day 2. The count does not go backward. If the phone's clock is set backward, the day on screen stays at the latest day already counted. It does not fall back to day 1. The stored start date stays where it is.

A pause does not change it. Yes does not change it. Letting it pass does not change it. Going back does not change it. No does not change it.

Turning protection off asks first. The question is about letting this journey go and starting again. It is separate from the pause. If you keep protection on, the day does not change and listed sites stay blocked. If you go ahead, today becomes day 1, the same reset as **Settings → Start day 1 from today**, and protection turns off. If Android itself turns the filter off, the day stays where it is. On iPhone, if iOS itself turns the Safari content blocker off, the day stays where it is too. The restart happens when you confirm it in Anchor.

**Settings → Start day 1 from today** still asks before it resets. It does not turn protection off by itself. The days already counted are not described as a failure.

## The pause, in order

1. **This is day N of {goal}.** Then a pause. You do not have to decide anything yet.
2. Rate the urge from 1 to 10.
3. Breathe slowly. One breath in, and a longer breath out, before Continue appears. The guide keeps going if you want to stay with it.
4. Notice sensations without acting.
5. The words **This will peak and pass in 5–20 minutes.** Most urges fade if they are not fed.
6. Things you can do with your body: 50–100 push-ups, squats, or burpees until you are exhausted; a cold shower; a run or a brisk walk outside. Any one is enough.
7. If the puzzle is on (it is on by default), tap the numbers from 1 to 9. Then the choice. Turn the puzzle off in Settings if you do not want it.
8. **Are you ready to give up?** That means: are you ready to give up this urge and leave the site closed. Yes and No are the same size. Yes does not open the site. It asks once more, **This feeling will peak and pass. Keep the site closed?** **Let it pass** continues. **Go back** returns to this question. No goes straight to its outcome.

**Practice the pause** on the home screen walks the same steps without blocking a site and without counting it. On iPhone this is the pause: iOS does not let Anchor draw it over Safari.

You can move back through the steps. You are not locked in.

There is no waiting period after a pause. While one pause is on screen, another does not open on top of it. After you leave it, a listed site can pause again immediately. A burst of lookups for the same visit (the address bar, plus several subdomains) is treated as one pause.

## Yes and No

Yes still means letting the urge pass and keeping the site closed. It is not a path that opens the site.

After Yes, before the outcome, Anchor asks: **This feeling will peak and pass. Keep the site closed?**

- **Let it pass** shows the existing outcome: "You let it pass." The site stays blocked. The day count does not change.
- **Go back** returns to **Are you ready to give up?** The day count does not change, and the site stays blocked.

No is unchanged.

| | Let it pass | Go back | No |
| --- | --- | --- | --- |
| Meaning | Give up this urge and leave the site closed. | Return to the question. | Not ready to give up the urge. |
| What you see | "You let it pass." The day line is still the same day. The site stays closed. | **Are you ready to give up?** again. | "Not yet. That is all right." The day count does not change, and the site stays closed. |
| Day count | Unchanged | Unchanged | Unchanged |
| Site | Stays blocked while protection is on | Stays blocked while protection is on | Stays blocked while protection is on |
| If you still want the site | Leave protection on, and the site stays unresolved. | Going back does not open it. | Turn protection off on the home screen. Anchor asks first. Going ahead starts day 1 again and listed sites can open. Keeping protection on leaves the day unchanged and the site blocked. |

**Done** after Let it pass closes the pause. If Anchor opened it from the browser, it tries to leave that page first: close the tab, or replace the address with a blank page, or step back. It tries again when the pause closes. If the address bar still shows a listed site, the pause opens again. The words stay "The site stays closed."

**Back to Anchor** after No opens the home screen, where the protection switch is. The same leave attempt runs.

What Anchor can enforce from here:

- While protection is on, ordinary DNS for a listed name, including subdomains, is answered on the phone with "no such name." A name with no ending is answered that way for every ending. That covers IPv4, IPv6, UDP, and TCP port 53.
- Browser access tries to close the tab or navigate away, and opens the pause again if the address bar still shows the site.

What still needs a phone, and what remains limited:

- Closing the tab depends on the browser exposing a close control that accessibility can press. That was not verified on a device. If the control is missing, Anchor rewrites the address to `about:blank` when the bar accepts text, and otherwise presses Back once, and only while the browser is the active window.
- One Back does not reliably close a tab. A page that has already loaded can remain in that tab until the close or the blank-page step succeeds.
- A browser's own secure DNS, and Android Private DNS, can still load the page. Anchor does not intercept encrypted DNS. The pause and the leave attempt are the enforcement for that case. They need browser access and "Appear over other apps."
- None of this was run on an emulator or a phone. There is no `androidTest` tree in this project.

Turning protection off stops the DNS filter. The app asks first. Going ahead also starts day 1 from today. Keeping protection on leaves the filter running. The accessibility service stays enabled in system settings, but Anchor ignores the address bar until you turn protection on again.

## Settings

- **Language.** English or 繁體中文. Saved on the phone, and used instead of only following the system language.
- **Goal name.** Renaming does not move the day count.
- **Sites.** Add, edit, or remove. You can type a name with no ending, such as `abc`, or a domain, or paste a link. A leading `www.` is removed before saving. A name blocks that exact name under every ending. Anchor does not keep a list of known endings, so this includes `abc.com`, `abc.ai`, `abc.ws`, `abc.co.uk`, and any other or future ending, plus subdomains such as `www.abc.com` and `m.abc.ws`. It does not block a longer or different name (`abcdef.com`, `xyzabc.com`, `abc-def.com`). It does not block a host that uses the name only as the ending (`something.abc`). A full domain such as `reddit.com` still blocks that domain and its subdomains only, not `reddit.ai` or `reddit.ws`. A pasted link is stored as its domain, so it follows the domain rule. The list is saved on the device.
- **Puzzle.** On or off. On by default.
- **Start day 1 from today.** Moves the count back to day 1 after you confirm. It does not turn protection off. Turning protection off on the home screen asks first, and going ahead uses this same reset.
- **Updates.** Checks the public GitHub releases for a newer version. Nothing is installed unless you choose it.

## Browsers the address bar watches

Chrome, Firefox, Samsung Internet, Edge, Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, the stock Android browser, and a few others in the same list, including nightly and regional builds of those browsers. Apps that are not in that list are still covered by the DNS filter when they use the phone's normal DNS. Anchor does not read other apps.

The address bar watch includes views the browser has marked as not important for accessibility, and it looks at the browser's windows rather than only the single active root. It does not recycle accessibility nodes, which current Android can crash on. Whether a given phone's address bar is actually found still has to be checked on that phone. The service is present and the unit tests cover host matching, but there is no device in this environment to prove Chrome, Firefox, or the others expose the bar.

## Updates

In **Settings**, **Check for an update** reads the public releases for https://github.com/hhi443981-art/anchor. The check uses the public releases API and does not send a token. Settings also checks once when you open it.

If a newer release has an APK, you can download it. Android then asks to install it. You may need to allow installs from Anchor. If you decline, nothing is installed. If this install is already up to date, Anchor says so. If there is no release, or GitHub cannot be reached, Anchor says so and stays as it is.

For that check to find a version, publish a GitHub Release on that repository and attach the APK. Tag it `v` plus the version name, for example `v1.0.1`, and name the file `anchor-<versionName>-<versionCode>.apk`, for example `anchor-1.0.1-2.apk`. The versionCode has to be higher than the installed one. The application id stays `com.developer.anchor`, and the APK has to be signed with the same key as the installed app, or Android will not replace it. A replacement keeps the list, the goal, and the day count.

Anchor only downloads an APK from that repository's release address. It does not install a file from another address.

## iPhone (iOS)

The iPhone app is the Xcode project `ios/Anchor.xcodeproj`. It is SwiftUI. The bundle identifier is `com.developer.anchor`. The Safari content blocker extension is `com.developer.anchor.ContentBlocker`. The deployment target in the project is iOS 16.0.

This is not an App Store submission. The iPhone app does not download or install a build from GitHub. Open it in Xcode. A paid Apple Developer account is required to install it on a physical iPhone. TestFlight or the App Store can come later, if you choose them. This repository does not submit the app.

### Open it in Xcode

1. On a Mac, install Xcode 15 or newer.
2. Open `ios/Anchor.xcodeproj`.
3. Select the **Anchor** scheme and your iPhone, or a simulator.
4. Choose your development team for both the **Anchor** app and the **AnchorContentBlocker** extension. Both use the app group `group.com.developer.anchor`.
5. Run.

The shared rules (day count, host matching, turning protection off, the pause Yes/No confirmation, content-blocker rules, and language) live in `ios/AnchorCore` and have unit tests:

```bash
cd ios/AnchorCore
swift test
```

The environment that added this project did not have `xcodebuild`, so the app and the extension were not compiled there. A Mac with Xcode is required to compile, try the screens, and install on a phone.

### Enable the Safari content blocker

Turn protection on in Anchor, then turn the extension on yourself:

**Settings → Safari → Extensions → Anchor.**

While protection is on, listed sites are blocked in Safari. A name with no ending, such as `abc`, blocks that name under every ending, including uncommon and unknown ones such as `abc.ws`, and subdomains such as `www.abc.com` and `m.abc.ws`. Anchor does not keep a list of known endings. `abcdef.com`, `xyzabc.com`, `abc-def.com`, and `something.abc` do not match that name. A full domain still blocks only that domain and its subdomains: `reddit.com` matches `www.reddit.com`, `m.reddit.com`, and `old.reddit.com`, and does not match `reddit.ai` or `preview.redd.it`. A leading `www.` is removed before saving. Rules are generated on the iPhone from the local list. They are not sent to a server.

After you confirm turning protection off, the blocker allows those sites again and today becomes day 1. Cancel leaves protection on, leaves the day unchanged, and listed sites stay blocked. That question is **Start this journey again?** It is not the pause **Yes**.

If iOS itself turns the content blocker off, Anchor does not reset the day.

### What iOS cannot do

- iOS does not allow Anchor to draw over Safari or any other app. There is no system-wide overlay pause.
- There is no accessibility service that can read Chrome, Opera, or another browser's address bar. The pause is a screen inside Anchor. **Practice the pause** walks the same steps and does not count them as a site visit.
- The content blocker works in Safari only. It does not block Chrome, Opera, or other browsers, and it does not block other apps.
- Anchor does not add a VPN on iPhone. The Android local `VpnService` stays on Android. A phone that already uses a VPN is left alone.
- There is no in-app GitHub install path on iOS.

Settings on iPhone are the language (English or 繁體中文), the goal name (renaming does not move the day), the site list, the puzzle (on by default), **Start day 1 from today** (it asks first and does not turn protection off), and this explanation of the limits.

## Privacy

The site list, the goal, the day count, the language, and the settings stay on the phone. Anchor does not upload them. There is no account, no ad, and no analytics.

On Android, backup is off. The DNS filter forwards lookups that are not on your list to 1.1.1.1 or 8.8.8.8 so the rest of the phone keeps working. Listed names are answered on the phone and are not forwarded. Settings can check the public GitHub releases. That check does not use a token.

On iPhone, the same information is stored in app files that are marked to stay out of iCloud backup. Uninstalling deletes them. The iPhone app does not check for updates and does not forward DNS. Content-blocker rules are generated on the device from the list.

[Privacy policy](PRIVACY.md)

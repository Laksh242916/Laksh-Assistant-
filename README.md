# JARVIS • Personal Assistant v0.3
Native Android prototype for supported voice and text actions. Android 7.0 (API 24)+; on-device wake session requires Android 12+ with a supported on-device speech recognizer. No paid AI API is required for native actions. No real model request, key, account, billing activation or incoming-call service is built into this APK.

## Install or update
1. Download **JARVIS-Personal-Assistant-v0.3.apk** to your Android phone and open it. It is signed with the same development certificate as v0.2, so Android should offer an update. Do not uninstall the older app unnecessarily (its data would be removed).
2. Android may ask to allow installation from your downloader. Only approve installation if you trust the file, then turn that installation permission back off. Do not disable Play Protect or bypass system restrictions.
3. Open JARVIS. Choose recognition language: English India (Hinglish support depends on your Android recognizer) or Hindi. Tap **Tap to speak** and grant the microphone when you want; or type a command. Android speech/TTS services may use their own provider/network.
4. **Set as assistant** optionally opens the Android assistant role chooser. Availability/shortcut differs by device. Revert in Android Settings > Apps > Default apps > Digital assistant app if desired.
5. Advanced features are individually opt-in in **Advanced**. Initial install does not enable accessibility, notification access, wake mode, cloud AI or daily reminder.

## Supported examples
| Command | Behavior |
|---|---|
| Friend ko call lagao | Local contact lookup, choose if ambiguous, confirm exact name/number, then direct call if allowed or dialer fallback. |
| WhatsApp pe Friend ko message karo, kab tak aaoge? | Confirm a reviewed WhatsApp draft, then tap Send in WhatsApp. SMS drafts behave similarly. Credential/OTP and code-like drafts are conservatively blocked. |
| YouTube pe Discrete Structure ka video chalao | Opens YouTube search results, select the video yourself. |
| Instagram kholo / open Spotify | Opens a matching visible installed app; confirms ambiguous matches. |
| Maps pe railway station / Google pe syllabus search karo | Map or browser search. |
| Alarm 7:30 am / 10 minute timer | Opens Android Clock editor; review and save. |
| Flashlight on / Torch band karo | Controls torch with optional permission and supported flash hardware. |
| Volume 50 percent | Changes media volume; reports rounded device setting. |
| WiFi settings / Bluetooth settings | Opens system settings; actual switches are up to Android/user. |
| Camera kholo / Calendar meeting with client | Opens camera or editable event draft. |
| Note revise graph theory / Show notes | Save encrypted local note and review it. |
| Remember language = Hindi / Recall language / Show memory | User-controlled encrypted SQLite preference storage, local substring retrieval, view/delete each entry. No automatic cloud use. |
| Daily briefing / Notification summary | On-demand local date, note/preference counts and app-level active notification counts if notification access is enabled. |
| Plan: volume 25 percent; what time is it; YouTube pe graph theory | Review multi-step local queue before dispatch. Volume/date/time can run together, other steps remain visible and individually advanced. Say next step or cancel plan. |
| What time is it / aaj ki date | Local time/date. |
| Ask AI explain graph theory | Optional general text Q&A; configure secure backend separately (v0.3 backend required). |
| Visual question | Select a non-sensitive image/screenshot or take a photo, inspect preview, confirm non-sensitive, then ask optional AI. No automatic capture. |

Say **confirm**, **cancel**, or **option 1** when an action is waiting for review. A language model may propose one supported phone action, but the app validates the typed action locally and asks before dispatch; calls and external message drafts still have their own review. Nothing in the AI output is executed as code.

## Optional advanced capabilities
### Local preference memory and notes
SQLite database with AES-GCM encrypted preference key/value records using Android Keystore. Individual items can be viewed and deleted in Advanced. Local notes encrypted; prior v0.2 notes migrate only after successful encryption. This is native encrypted SQLite, not Jetpack Room. The app does not send this memory, contacts, notification data or screen text to the AI backend. Local retrieval is explicit keyword/substring matching, not vector RAG. Do not store or dictate credentials.

### Wake phrase
Advanced > Wake phrase. Arm the visible app for up to 90 seconds while Android's **on-device** speech recognizer is supported. Say “Hey JARVIS” / “हे जार्विस”. Non-wake speech is discarded by app logic. Stop by tapping the microphone bar or leaving the app; there is no always-on or background microphone. Unsupported language/recognizer stops the feature without falling back to cloud wake listening. Tap-to-speak remains available.

### Safe screen bubble
Advanced > Enable or hide screen bubble. Review the permission explanation and choose JARVIS in Android Accessibility settings only if desired. Some OEMs restrict sideloaded accessibility apps; don't bypass these protections. The bubble appears only after opt-in and shows explicit controls. The service intentionally ignores every background window event. It accesses the active UI only on an explicit visible bubble action in **YouTube, Calculator or Wikipedia**. Read shows local visible labels; tap offers a small safe control-label allowlist and checks fresh state; scroll requires a single safe scroll area. Password/OTP/payment/login/private/unknown screens, ambiguous targets, changed screens and locked device are blocked. No arbitrary coordinates, typing, screen screenshots, uploads or hidden actions. Hide bubble or revoke in Android Accessibility settings.

### Notification counts and daily briefing
Advanced > Notification count access opens optional Android access setting. The listener intentionally never retrieves notification title/body/extras or records event history. On a manual briefing, it counts currently active notifications by package/app (not necessarily unread); no content or AI transmission. Advanced > Daily briefing schedule lets you choose an inexact daily reminder. The scheduled notification is generic and opens local briefing when tapped; Android may delay it. Turn off anytime in Advanced. Notification permission only requested for that schedule.

### AI chat, model choice, selected images
Tap AI Q&A, enter your **own HTTPS backend endpoint and its private backend access token**. Never enter an OpenAI/OpenRouter key into the APK. See `backend/README.md`. Profiles Server default/Fast/Smart map only to configured server-side model/provider choices. Context optional: up to six recent AI text messages, in session memory, cleared on disable/close or Clear context; not local phone data. An unknown command is only forwarded after an explicit review. Images are manually selected or taken, previewed and re-encoded to JPEG without original metadata. **Do not select private messages, financial/identity/account screens, passwords, OTPs, notifications or other sensitive images.** The app lacks a reliable on-device OCR secret detector; only upload after inspecting the preview and confirming it contains no sensitive information. Image requests never produce phone tool proposals or include prior context.

## Limitations / what is not implemented
This is a real native assistant foundation, not unrestricted Siri or full phone remote control. No always-on background wake word, realtime streamed voice conversation, arbitrary web/app UI automation, on-device LLM, vector RAG, covert microphone/recording, incoming-carrier-call AI answering, automatic WhatsApp Send, passwords/OTP collection, banking/payment/credential actions, lock bypass or automated video selection. Android and individual apps retain control of permissions and actions. The separate no-answer voice receptionist architecture is in [docs/CALL_HANDLING.md](docs/CALL_HANDLING.md), not an enabled feature. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Build source
Use Android Studio / SDK 35, JDK 17, Gradle 8.9 (AGP 8.7.3) to build `app`. Or on Linux x86_64, `./setup-toolchain.sh` then `./build-local.sh` using Android SDK 35/35.0.0 build-tools, Java runtime and ECJ. Source ZIP contains no private signing key, no downloaded SDK, no APK, no actual contact data or secrets. To produce an update, retain the original local development signing key; independently signed builds may require uninstalling current APK first. The included project is plain native modular Java, not a complete Jetpack MVVM implementation.

### Verification and test plan
- `./test-parser.sh`: 47 ordinary parser cases + 42 safety, plan and memory-grammar cases.
- `cd backend && node --test`: authenticated/default-deny, context, model profile, OpenRouter and OpenAI mocked Responses API, image, proposal validation, health and error cases. No real requests.
- APK compiled with Android API 35 resource linker, Java compiler, D8 and signed/verified with apksigner.
- No Android device/emulator was connected during build. Real recognition, role, encrypted Keystore, visual picker, accessibility overlay, notification settings, alarm delivery and device/OEM behavior need a physical-device acceptance test. Do not treat compile/mock passing as proof of hardware behavior.
- Check permissions one at a time; first trial cancel a call, then use a trusted contact if desired. Verify message drafts without sending. Test local encrypted memory add/search/delete. Test accessibility only on safe apps, ensure blocked apps remain blocked and revoke access after test. Test wake mode timing and leaving UI. Keep cloud AI off until backend/provider/budget configured and authorized.

Sources: Android common intents https://developer.android.com/guide/components/intents-common ; SpeechRecognizer https://developer.android.com/reference/android/speech/SpeechRecognizer ; accessibility https://developer.android.com/reference/android/accessibilityservice/AccessibilityService ; photo picker https://developer.android.com/training/data-storage/shared/photo-picker ; notification listener https://developer.android.com/reference/android/service/notification/NotificationListenerService .

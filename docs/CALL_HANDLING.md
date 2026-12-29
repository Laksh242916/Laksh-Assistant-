# Incoming-call AI agent — feasibility and safe architecture (not implemented)
The Android application implements **outgoing** calls only, after a user confirmation. It does not answer incoming carrier calls, record, capture the far-end audio, inject phone audio or modify carrier settings. Do not enable an app that claims to bypass these restrictions.

## Why a separate telephony route is necessary
Android's normal third-party app cannot capture PSTN call uplink/downlink audio: the Android sharing-audio-input documentation reserves voice-call capture to privileged preinstalled apps with CAPTURE_AUDIO_OUTPUT. A call-screening service responds within five seconds before ringing and can allow/block a call; it is not an audio bridge or voice receptionist. An InCallService/default dialer may manage calls but does not provide the ordinary third-party device with a reliable bidirectional carrier-audio stream.

Official sources:
- https://developer.android.com/media/platform/sharing-audio-input
- https://developer.android.com/reference/android/telecom/CallScreeningService
- https://developer.android.com/reference/android/media/MediaRecorder.AudioSource#VOICE_CALL

## Possible separately provisioned service
1. Choose a dedicated business / non-OTP number; avoid forwarding a personal number that receives bank and account-verification voice calls.
2. Confirm carrier permits **no-answer conditional forwarding** to the chosen Indian virtual number and its applicable charges. Carrier timer settings control the delay; 3–4 rings cannot be guaranteed exactly. Do not use undocumented MMI codes or change forwarding until the user approves the exact destination and carrier behavior.
3. Choose a lawful Indian telephony provider that supports a bidirectional media stream/voice agent, and review pricing, number provisioning, privacy/retention and required regional compliance. The user must approve the provider and telephony setup. Example official carrier/provider information:
   - Jio: https://www.jio.com/help/faq/mobile/services/hd-voice/what-are-different-types-of-call-forwarding/
   - Airtel: https://www.airtel.in/blog/airtel-app/call-forwarding-in-airtel/
   - Exotel voice agent: https://exotel.com/build/set-up-a-voice-agent-for-your-phone-number-in-an-afternoon/
4. Create a provider-hosted or authenticated webhook that verifies provider signatures and joins the caller media stream. Connect to an explicitly chosen real-time voice model with limits. The first greeting should identify itself as an AI assistant, e.g. “Hello, I’m the recipient’s AI assistant. They are unavailable. I can take a short message if you agree.” Do not impersonate the recipient.
5. Do not request OTPs, passwords, bank details, account codes or other credentials. Warn that verification calls cannot be safely distinguished in advance on a forwarded personal SIM. For sensitive topics, end automated intake and direct the caller to a human. Store only a minimal user-approved message and clear data on request. Do not silently record callers.
6. Test with the owner's trusted test caller and check carrier timeout, disclosure, hangup, disabling forwarding, cost and deletion. Keep a manual kill switch. Real-time voice provider, carrier, number, webhook credentials, consent/retention policy and actual call tests remain prerequisites.

No carrier settings, account purchases, forwarding changes, telephony provisioning, real-time API calls or recordings were performed. There is no placeholder “answer after 4 rings” switch in this APK.

package com.worksphere.secretary.telephony.domain.service;

import com.twilio.twiml.VoiceResponse;
import com.twilio.twiml.voice.Gather;
import com.twilio.twiml.voice.Hangup;
import com.twilio.twiml.voice.Connect;
import com.twilio.twiml.voice.Parameter;
import com.twilio.twiml.voice.Pause;
import com.twilio.twiml.voice.Say;
import com.twilio.twiml.voice.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Domain service for generating TwiML responses.
 * <p>
 * TwiML (Twilio Markup Language) is XML-based instructions
 * that tell Twilio what to do when receiving a call or SMS.
 */
@Service
public class TwiMLGenerator {

    private static final Logger logger = LoggerFactory.getLogger(TwiMLGenerator.class);

    /**
     * Generates TwiML for an incoming call (initial response).
     * <p>
     * This provides a greeting message and sets up status callbacks.
     *
     * @param callSid the Twilio Call SID
     * @param statusCallbackUrl the URL for status callbacks
     * @return TwiML XML string
     */
    public String generateIncomingCallResponse(String callSid, String statusCallbackUrl) {
        logger.debug("Generating incoming call TwiML for call {}", callSid);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder("Witamy w wirtualnym biurze. Proszę czekać, łączymy.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .pause(new Pause.Builder().length(1).build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate incoming call TwiML", e);
            return generateErrorResponse("Przepraszamy, wystąpił błąd systemowy.");
        }
    }

    /**
     * Generates TwiML for connecting to WebSocket for media streaming.
     * Embeds the given authentication token as a {@code <Parameter>} so Twilio
     * forwards it in the {@code start} event's {@code customParameters}.
     *
     * @param streamUrl the WebSocket URL for media streaming
     * @param token     short-lived JWT for stream authentication
     * @return TwiML XML string
     */
    public String generateStreamResponse(String streamUrl, String token) {
        logger.debug("Generating stream TwiML for URL {}", streamUrl);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder("Połączono z wirtualnym sekretarzem.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .connect(new Connect.Builder()
                            .stream(new Stream.Builder()
                                    .url(streamUrl)
                                    .parameter(new Parameter.Builder()
                                            .name("token")
                                            .value(token)
                                            .build())
                                    .build())
                            .build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate stream TwiML", e);
            return generateErrorResponse("Przepraszamy, nie udało się połączyć z wirtualnym sekretarzem.");
        }
    }

    /**
     * Generates TwiML for call recording.
     *
     * @param recordingStatusCallbackUrl the URL for recording status callbacks
     * @param maxLength maximum recording length in seconds
     * @return TwiML XML string
     */
    public String generateRecordingResponse(String recordingStatusCallbackUrl, int maxLength) {
        logger.debug("Generating recording TwiML with max length {} seconds", maxLength);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder("Nagrywamy rozmowę.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .record(new com.twilio.twiml.voice.Record.Builder()
                            .maxLength(maxLength)
                            .recordingStatusCallback(recordingStatusCallbackUrl)
                            .recordingStatusCallbackMethod(com.twilio.http.HttpMethod.POST)
                            .playBeep(false)
                            .trim(com.twilio.twiml.voice.Record.Trim.TRIM_SILENCE)
                            .build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate recording TwiML", e);
            return generateErrorResponse("Przepraszamy, nie udało się rozpocząć nagrywania.");
        }
    }

    /**
     * Generates TwiML for ending a call with a message.
     *
     * @param message the farewell message
     * @return TwiML XML string
     */
    public String generateHangupResponse(String message) {
        logger.debug("Generating hangup TwiML with message: {}", message);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(message)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate hangup TwiML", e);
            return generateErrorResponse("Do widzenia.");
        }
    }

    /**
     * Generates TwiML for an error response.
     *
     * @param errorMessage the error message to speak
     * @return TwiML XML string
     */
    public String generateErrorResponse(String errorMessage) {
        logger.debug("Generating error TwiML with message: {}", errorMessage);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(errorMessage)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .pause(new Pause.Builder().length(1).build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate error TwiML", e);
            // Fallback to minimal TwiML
            return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                    "<Response><Hangup/></Response>";
        }
    }

    /**
     * Generates TwiML for a simple greeting.
     *
     * @param greeting the greeting message
     * @return TwiML XML string
     */
    public String generateGreeting(String greeting) {
        logger.debug("Generating greeting TwiML");

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(greeting)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate greeting TwiML", e);
            return generateErrorResponse("Witamy.");
        }
    }

    /**
     * Generates TwiML for gathering user input (DTMF tones).
     * <p>
     * This can be used for IVR functionality in future phases.
     *
     * @param prompt the prompt message
     * @param actionUrl the URL to POST gathered digits
     * @param numDigits number of digits to gather
     * @return TwiML XML string
     */
    public String generateGatherResponse(String prompt, String actionUrl, int numDigits) {
        logger.debug("Generating gather TwiML for {} digits", numDigits);

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .gather(new Gather.Builder()
                            .say(new Say.Builder(prompt)
                                    .language(Say.Language.PL_PL)
                                    .voice(Say.Voice.WOMAN)
                                    .build())
                            .action(actionUrl)
                            .method(com.twilio.http.HttpMethod.POST)
                            .numDigits(numDigits)
                            .timeout(5)
                            .build())
                    .say(new Say.Builder("Nie otrzymaliśmy żadnej odpowiedzi. Rozłączamy.")
                            .language(Say.Language.PL_PL)
                            .build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate gather TwiML", e);
            return generateErrorResponse("Przepraszamy, wystąpił błąd.");
        }
    }

    /**
     * Generates TwiML for dialing/transferring to a phone number.
     * <p>
     * Includes fallback to voicemail if the number doesn't answer.
     *
     * @param phoneNumber the phone number to dial
     * @param callerIdOverride optional caller ID to display (uses Twilio number if null)
     * @param actionUrl URL to call when dial completes
     * @param voicemailUrl fallback URL for voicemail if no answer
     * @return TwiML XML string
     */
    public String generateDialTwiML(
            String phoneNumber,
            String callerIdOverride,
            String actionUrl,
            String voicemailUrl
    ) {
        logger.debug("Generating dial TwiML for number {}", phoneNumber);

        try {
            com.twilio.twiml.voice.Dial.Builder dialBuilder = new com.twilio.twiml.voice.Dial.Builder()
                    .timeout(30)
                    .action(actionUrl)
                    .method(com.twilio.http.HttpMethod.POST);

            if (callerIdOverride != null && !callerIdOverride.isBlank()) {
                dialBuilder.callerId(callerIdOverride);
            }

            dialBuilder.number(new com.twilio.twiml.voice.Number.Builder(phoneNumber).build());

            VoiceResponse.Builder responseBuilder = new VoiceResponse.Builder()
                    .say(new Say.Builder("Łączę z naszym pracownikiem.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .dial(dialBuilder.build());

            // Add fallback to voicemail if dial fails
            if (voicemailUrl != null && !voicemailUrl.isBlank()) {
                responseBuilder
                        .say(new Say.Builder("Przepraszamy, nikt nie odpowiada. Proszę zostawić wiadomość.")
                                .language(Say.Language.PL_PL)
                                .voice(Say.Voice.WOMAN)
                                .build())
                        .redirect(new com.twilio.twiml.voice.Redirect.Builder(voicemailUrl)
                                .method(com.twilio.http.HttpMethod.POST)
                                .build());
            } else {
                responseBuilder.hangup(new Hangup.Builder().build());
            }

            return responseBuilder.build().toXml();
        } catch (Exception e) {
            logger.error("Failed to generate dial TwiML", e);
            return generateErrorResponse("Przepraszamy, nie udało się połączyć.");
        }
    }

    /**
     * Generates TwiML for voicemail recording.
     *
     * @param greeting the greeting message to play before recording
     * @param maxRecordingLength maximum recording length in seconds
     * @param callbackUrl URL to call when recording is complete
     * @return TwiML XML string
     */
    public String generateVoicemailTwiML(
            String greeting,
            int maxRecordingLength,
            String callbackUrl
    ) {
        logger.debug("Generating voicemail TwiML with max length {} seconds", maxRecordingLength);

        String greetingMessage = (greeting != null && !greeting.isBlank())
                ? greeting
                : "Proszę zostawić wiadomość po sygnale. Oddzwonimy tak szybko jak to możliwe.";

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(greetingMessage)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .pause(new Pause.Builder().length(1).build())
                    .record(new com.twilio.twiml.voice.Record.Builder()
                            .maxLength(maxRecordingLength)
                            .recordingStatusCallback(callbackUrl)
                            .recordingStatusCallbackMethod(com.twilio.http.HttpMethod.POST)
                            .playBeep(true)
                            .trim(com.twilio.twiml.voice.Record.Trim.TRIM_SILENCE)
                            .transcribe(false)
                            .build())
                    .say(new Say.Builder("Dziękujemy za pozostawienie wiadomości. Do widzenia.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate voicemail TwiML", e);
            return generateErrorResponse("Przepraszamy, nie udało się rozpocząć nagrywania.");
        }
    }

    /**
     * Generates TwiML for message recording (similar to voicemail but with different prompt).
     *
     * @param prompt the prompt message before recording
     * @param maxRecordingLength maximum recording length in seconds
     * @param callbackUrl URL to call when recording is complete
     * @return TwiML XML string
     */
    public String generateMessageRecordingTwiML(
            String prompt,
            int maxRecordingLength,
            String callbackUrl
    ) {
        logger.debug("Generating message recording TwiML with max length {} seconds", maxRecordingLength);

        String promptMessage = (prompt != null && !prompt.isBlank())
                ? prompt
                : "Proszę zostawić wiadomość. Skontaktujemy się z Tobą tak szybko jak to możliwe.";

        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(promptMessage)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .pause(new Pause.Builder().length(1).build())
                    .record(new com.twilio.twiml.voice.Record.Builder()
                            .maxLength(maxRecordingLength)
                            .recordingStatusCallback(callbackUrl)
                            .recordingStatusCallbackMethod(com.twilio.http.HttpMethod.POST)
                            .playBeep(true)
                            .trim(com.twilio.twiml.voice.Record.Trim.TRIM_SILENCE)
                            .transcribe(false)
                            .build())
                    .say(new Say.Builder("Dziękujemy. Do widzenia.")
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate message recording TwiML", e);
            return generateErrorResponse("Przepraszamy, nie udało się rozpocząć nagrywania.");
        }
    }
}

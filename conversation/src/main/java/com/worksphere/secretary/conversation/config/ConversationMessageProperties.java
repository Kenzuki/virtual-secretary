package com.worksphere.secretary.conversation.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Externalized configuration for all user-facing Polish message strings in the conversation module.
 * <p>
 * All messages can be overridden via {@code application.yml} under the {@code conversation.messages} prefix,
 * or via environment variables (e.g. {@code CONVERSATION_MESSAGES_ESCALATION_MESSAGE}).
 */
@ConfigurationProperties(prefix = "conversation.messages")
@Validated
public record ConversationMessageProperties(

    // --- DefaultConversationOrchestrator ---

    @NotBlank
    @DefaultValue("Połączę Cię teraz z jednym z naszych pracowników.")
    String escalationMessage,

    @NotBlank
    @DefaultValue("Mam trudności ze zrozumieniem.")
    String veryLowConfidenceMessage,

    @NotBlank
    @DefaultValue("Dziękuję za telefon. Miłego dnia!")
    String goodbyeFallbackMessage,

    @NotBlank
    @DefaultValue("Dzień dobry! W czym mogę dziś pomóc?")
    String greetingFallbackMessage,

    @NotBlank
    @DefaultValue("Chętnie udzielę informacji.")
    String infoQueryFallbackMessage,

    @NotBlank
    @DefaultValue("Przepraszam, wystąpił problem z podanymi informacjami. ")
    String validationErrorPrefix,

    @NotBlank
    @DefaultValue("Świetnie! Mam wszystkie potrzebne informacje. Pozwól, że potwierdzę szczegóły.")
    String allSlotsFilledMessage,

    @NotBlank
    @DefaultValue("Pracuję nad zebraniem potrzebnych informacji.")
    String slotFillingFallbackMessage,

    // --- DefaultClarificationStrategy — slot prompts ---

    @NotBlank
    @DefaultValue("Jak mam się do Pana/Pani zwracać?")
    String slotPromptCustomerName,

    @NotBlank
    @DefaultValue("Jaki numer telefonu mam wpisać?")
    String slotPromptCustomerPhone,

    @NotBlank
    @DefaultValue("Jaki adres e-mail mam wpisać?")
    String slotPromptCustomerEmail,

    @NotBlank
    @DefaultValue("Jakiego rodzaju usługa Pana/Panią interesuje?")
    String slotPromptServiceType,

    @NotBlank
    @DefaultValue("Na kiedy chce Pan/Pani umówić wizytę?")
    String slotPromptDatetimeIso,

    @NotBlank
    @DefaultValue("Jaka data byłaby dla Pana/Pani najlepsza?")
    String slotPromptPreferredDate,

    @NotBlank
    @DefaultValue("O której godzinie woli Pan/Pani przyjść?")
    String slotPromptPreferredTime,

    @NotBlank
    @DefaultValue("Czy może Pan/Pani podać %s?")
    String slotPromptGenericFormat,

    // --- DefaultClarificationStrategy — intent clarification ---

    @NotBlank
    @DefaultValue("Przepraszam, nie zrozumiałem. Jak mogę pomóc?")
    String intentClarificationUnknown,

    @NotBlank
    @DefaultValue("Chcę się upewnić — chce Pan/Pani %s. Czy dobrze rozumiem?")
    String intentClarificationSingleFormat,

    @NotBlank
    @DefaultValue("Nie jestem pewien, co chce Pan/Pani zrobić. Czy chce Pan/Pani umówić, przełożyć czy odwołać wizytę?")
    String intentClarificationMultiple,

    // --- DefaultClarificationStrategy — validation ---

    @NotBlank
    @DefaultValue("Przepraszam, '%s' to nieprawidłowy numer telefonu. Czy może Pan/Pani podać numer w formacie np. 555-1234 lub (555) 123-4567?")
    String validationPhoneErrorFormat,

    @NotBlank
    @DefaultValue("Przepraszam, '%s' to nieprawidłowy adres e-mail. Czy może Pan/Pani podać poprawny adres?")
    String validationEmailErrorFormat,

    @NotBlank
    @DefaultValue("Przepraszam, nie rozumiem podanej daty i godziny. Kiedy chce Pan/Pani umówić wizytę? Na przykład: 'jutro o 14:00' lub 'w poniedziałek o 10:00'.")
    String validationDatetimeError,

    @NotBlank
    @DefaultValue("Przepraszam, wartość '%s' jest nieprawidłowa dla pola %s. %s")
    String validationGenericErrorFormat,

    // --- DefaultClarificationStrategy — intent descriptions ---

    @NotBlank
    @DefaultValue("umówić wizytę")
    String intentDescBookAppointment,

    @NotBlank
    @DefaultValue("przełożyć wizytę")
    String intentDescReschedule,

    @NotBlank
    @DefaultValue("odwołać wizytę")
    String intentDescCancel,

    @NotBlank
    @DefaultValue("uzyskać informacje")
    String intentDescInfoQuery,

    @NotBlank
    @DefaultValue("przywitać się")
    String intentDescGreeting,

    @NotBlank
    @DefaultValue("zakończyć rozmowę")
    String intentDescGoodbye,

    @NotBlank
    @DefaultValue("porozmawiać z konsultantem")
    String intentDescEscalate,

    @NotBlank
    @DefaultValue("wyjaśnić coś")
    String intentDescClarification,

    @NotBlank
    @DefaultValue("pomóc Panu/Pani z czymś")
    String intentDescUnknown,

    // --- LookupFAQAction ---

    @NotBlank
    @DefaultValue("Nie udało mi się ustalić informacji, której potrzebujesz.")
    String lookupNoQueryMessage,

    @NotBlank
    @DefaultValue("Nie udało mi się znaleźć odpowiedzi na Twoje pytanie. Czy chcesz porozmawiać z kimś z naszego zespołu?")
    String lookupNoResultsMessage,

    @NotBlank
    @DefaultValue("Aktualnie mam problem z ustaleniem odpowiedzi na Twoje pytanie.")
    String lookupErrorMessage,

    // --- ConversationApplicationService ---

    @NotBlank
    @DefaultValue("Wystąpił błąd: ")
    String actionFailurePrefix,

    @NotBlank
    @DefaultValue("Nieznany błąd")
    String actionFailureUnknown,

    @NotBlank
    @DefaultValue("Nie udało mi się wykonać tej czynności. Proszę spróbować ponownie.")
    String actionUnsuccessfulMessage,

    @NotBlank
    @DefaultValue("Rezerwacja potwierdzona")
    String bookingConfirmedMessage,

    @NotBlank
    @DefaultValue("Proszę zaczekać, łączę z jednym z naszych pracowników.")
    String transferHumanMessage,

    // --- ClaudeNaturalLanguageUnderstanding ---

    @NotBlank
    @DefaultValue("Przepraszam, wystąpił problem. Czy możesz powtórzyć?")
    String nluApiFailureMessage,

    // --- ClaudeResponseParser ---

    @NotBlank
    @DefaultValue("Przepraszam, nie zrozumiałem. Czy mógłby Pan/Pani powtórzyć?")
    String parserFallbackMessage

) {
    public ConversationMessageProperties {
        if (escalationMessage == null || escalationMessage.isBlank())
            throw new IllegalArgumentException("escalationMessage must not be blank");
        if (veryLowConfidenceMessage == null || veryLowConfidenceMessage.isBlank())
            throw new IllegalArgumentException("veryLowConfidenceMessage must not be blank");
        if (goodbyeFallbackMessage == null || goodbyeFallbackMessage.isBlank())
            throw new IllegalArgumentException("goodbyeFallbackMessage must not be blank");
        if (greetingFallbackMessage == null || greetingFallbackMessage.isBlank())
            throw new IllegalArgumentException("greetingFallbackMessage must not be blank");
        if (infoQueryFallbackMessage == null || infoQueryFallbackMessage.isBlank())
            throw new IllegalArgumentException("infoQueryFallbackMessage must not be blank");
        if (validationErrorPrefix == null || validationErrorPrefix.isBlank())
            throw new IllegalArgumentException("validationErrorPrefix must not be blank");
        if (allSlotsFilledMessage == null || allSlotsFilledMessage.isBlank())
            throw new IllegalArgumentException("allSlotsFilledMessage must not be blank");
        if (slotFillingFallbackMessage == null || slotFillingFallbackMessage.isBlank())
            throw new IllegalArgumentException("slotFillingFallbackMessage must not be blank");
        if (slotPromptCustomerName == null || slotPromptCustomerName.isBlank())
            throw new IllegalArgumentException("slotPromptCustomerName must not be blank");
        if (slotPromptCustomerPhone == null || slotPromptCustomerPhone.isBlank())
            throw new IllegalArgumentException("slotPromptCustomerPhone must not be blank");
        if (slotPromptCustomerEmail == null || slotPromptCustomerEmail.isBlank())
            throw new IllegalArgumentException("slotPromptCustomerEmail must not be blank");
        if (slotPromptServiceType == null || slotPromptServiceType.isBlank())
            throw new IllegalArgumentException("slotPromptServiceType must not be blank");
        if (slotPromptDatetimeIso == null || slotPromptDatetimeIso.isBlank())
            throw new IllegalArgumentException("slotPromptDatetimeIso must not be blank");
        if (slotPromptPreferredDate == null || slotPromptPreferredDate.isBlank())
            throw new IllegalArgumentException("slotPromptPreferredDate must not be blank");
        if (slotPromptPreferredTime == null || slotPromptPreferredTime.isBlank())
            throw new IllegalArgumentException("slotPromptPreferredTime must not be blank");
        if (slotPromptGenericFormat == null || slotPromptGenericFormat.isBlank())
            throw new IllegalArgumentException("slotPromptGenericFormat must not be blank");
        if (intentClarificationUnknown == null || intentClarificationUnknown.isBlank())
            throw new IllegalArgumentException("intentClarificationUnknown must not be blank");
        if (intentClarificationSingleFormat == null || intentClarificationSingleFormat.isBlank())
            throw new IllegalArgumentException("intentClarificationSingleFormat must not be blank");
        if (intentClarificationMultiple == null || intentClarificationMultiple.isBlank())
            throw new IllegalArgumentException("intentClarificationMultiple must not be blank");
        if (validationPhoneErrorFormat == null || validationPhoneErrorFormat.isBlank())
            throw new IllegalArgumentException("validationPhoneErrorFormat must not be blank");
        if (validationEmailErrorFormat == null || validationEmailErrorFormat.isBlank())
            throw new IllegalArgumentException("validationEmailErrorFormat must not be blank");
        if (validationDatetimeError == null || validationDatetimeError.isBlank())
            throw new IllegalArgumentException("validationDatetimeError must not be blank");
        if (validationGenericErrorFormat == null || validationGenericErrorFormat.isBlank())
            throw new IllegalArgumentException("validationGenericErrorFormat must not be blank");
        if (intentDescBookAppointment == null || intentDescBookAppointment.isBlank())
            throw new IllegalArgumentException("intentDescBookAppointment must not be blank");
        if (intentDescReschedule == null || intentDescReschedule.isBlank())
            throw new IllegalArgumentException("intentDescReschedule must not be blank");
        if (intentDescCancel == null || intentDescCancel.isBlank())
            throw new IllegalArgumentException("intentDescCancel must not be blank");
        if (intentDescInfoQuery == null || intentDescInfoQuery.isBlank())
            throw new IllegalArgumentException("intentDescInfoQuery must not be blank");
        if (intentDescGreeting == null || intentDescGreeting.isBlank())
            throw new IllegalArgumentException("intentDescGreeting must not be blank");
        if (intentDescGoodbye == null || intentDescGoodbye.isBlank())
            throw new IllegalArgumentException("intentDescGoodbye must not be blank");
        if (intentDescEscalate == null || intentDescEscalate.isBlank())
            throw new IllegalArgumentException("intentDescEscalate must not be blank");
        if (intentDescClarification == null || intentDescClarification.isBlank())
            throw new IllegalArgumentException("intentDescClarification must not be blank");
        if (intentDescUnknown == null || intentDescUnknown.isBlank())
            throw new IllegalArgumentException("intentDescUnknown must not be blank");
        if (lookupNoQueryMessage == null || lookupNoQueryMessage.isBlank())
            throw new IllegalArgumentException("lookupNoQueryMessage must not be blank");
        if (lookupNoResultsMessage == null || lookupNoResultsMessage.isBlank())
            throw new IllegalArgumentException("lookupNoResultsMessage must not be blank");
        if (lookupErrorMessage == null || lookupErrorMessage.isBlank())
            throw new IllegalArgumentException("lookupErrorMessage must not be blank");
        if (actionFailurePrefix == null || actionFailurePrefix.isBlank())
            throw new IllegalArgumentException("actionFailurePrefix must not be blank");
        if (actionFailureUnknown == null || actionFailureUnknown.isBlank())
            throw new IllegalArgumentException("actionFailureUnknown must not be blank");
        if (actionUnsuccessfulMessage == null || actionUnsuccessfulMessage.isBlank())
            throw new IllegalArgumentException("actionUnsuccessfulMessage must not be blank");
        if (bookingConfirmedMessage == null || bookingConfirmedMessage.isBlank())
            throw new IllegalArgumentException("bookingConfirmedMessage must not be blank");
        if (transferHumanMessage == null || transferHumanMessage.isBlank())
            throw new IllegalArgumentException("transferHumanMessage must not be blank");
        if (nluApiFailureMessage == null || nluApiFailureMessage.isBlank())
            throw new IllegalArgumentException("nluApiFailureMessage must not be blank");
        if (parserFallbackMessage == null || parserFallbackMessage.isBlank())
            throw new IllegalArgumentException("parserFallbackMessage must not be blank");
    }

    /**
     * Creates a {@code ConversationMessageProperties} instance with all default values hardcoded.
     * Intended for use in tests as a zero-argument starting point.
     */
    public static ConversationMessageProperties withDefaults() {
        return new ConversationMessageProperties(
            "Połączę Cię teraz z jednym z naszych pracowników.",
            "Mam trudności ze zrozumieniem.",
            "Dziękuję za telefon. Miłego dnia!",
            "Dzień dobry! W czym mogę dziś pomóc?",
            "Chętnie udzielę informacji.",
            "Przepraszam, wystąpił problem z podanymi informacjami. ",
            "Świetnie! Mam wszystkie potrzebne informacje. Pozwól, że potwierdzę szczegóły.",
            "Pracuję nad zebraniem potrzebnych informacji.",
            "Jak mam się do Pana/Pani zwracać?",
            "Jaki numer telefonu mam wpisać?",
            "Jaki adres e-mail mam wpisać?",
            "Jakiego rodzaju usługa Pana/Panią interesuje?",
            "Na kiedy chce Pan/Pani umówić wizytę?",
            "Jaka data byłaby dla Pana/Pani najlepsza?",
            "O której godzinie woli Pan/Pani przyjść?",
            "Czy może Pan/Pani podać %s?",
            "Przepraszam, nie zrozumiałem. Jak mogę pomóc?",
            "Chcę się upewnić — chce Pan/Pani %s. Czy dobrze rozumiem?",
            "Nie jestem pewien, co chce Pan/Pani zrobić. Czy chce Pan/Pani umówić, przełożyć czy odwołać wizytę?",
            "Przepraszam, '%s' to nieprawidłowy numer telefonu. Czy może Pan/Pani podać numer w formacie np. 555-1234 lub (555) 123-4567?",
            "Przepraszam, '%s' to nieprawidłowy adres e-mail. Czy może Pan/Pani podać poprawny adres?",
            "Przepraszam, nie rozumiem podanej daty i godziny. Kiedy chce Pan/Pani umówić wizytę? Na przykład: 'jutro o 14:00' lub 'w poniedziałek o 10:00'.",
            "Przepraszam, wartość '%s' jest nieprawidłowa dla pola %s. %s",
            "umówić wizytę",
            "przełożyć wizytę",
            "odwołać wizytę",
            "uzyskać informacje",
            "przywitać się",
            "zakończyć rozmowę",
            "porozmawiać z konsultantem",
            "wyjaśnić coś",
            "pomóc Panu/Pani z czymś",
            "Nie udało mi się ustalić informacji, której potrzebujesz.",
            "Nie udało mi się znaleźć odpowiedzi na Twoje pytanie. Czy chcesz porozmawiać z kimś z naszego zespołu?",
            "Aktualnie mam problem z ustaleniem odpowiedzi na Twoje pytanie.",
            "Wystąpił błąd: ",
            "Nieznany błąd",
            "Nie udało mi się wykonać tej czynności. Proszę spróbować ponownie.",
            "Rezerwacja potwierdzona",
            "Proszę zaczekać, łączę z jednym z naszych pracowników.",
            "Przepraszam, wystąpił problem. Czy możesz powtórzyć?",
            "Przepraszam, nie zrozumiałem. Czy mógłby Pan/Pani powtórzyć?"
        );
    }
}

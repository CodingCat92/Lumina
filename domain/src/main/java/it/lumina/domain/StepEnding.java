package it.lumina.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only the closing sequence of a guided step. Never manufacture missing tags. */
final class StepEnding {
    private StepEnding() {}

    private static final String GAP = "[\\s\\p{Z}\\u200B\\u2060\\uFEFF]*+";
    private static final String EDGE = "[\\t \\p{Zs}\\u200B\\u2060\\uFEFF]*+";
    private static final Pattern END = Pattern.compile(
        "(?:\\A|(?<=[\\r\\n]))" + EDGE +
        "(?:(@FINE_(?:QUIZ|ABBINAMENTO))" + GAP + ")?(@FINE_TAPPA)" + GAP +
        "(@FINE_LUMINA)" + GAP + "(?:```" + GAP + ")?\\z",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TOKEN = Pattern.compile(
        "@FINE_LUMINA(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE
    );

    static String normalize(String text) {
        Matcher m = END.matcher(text);
        if (!m.find()) return text;
        String quiz = m.group(1) == null ? "" : m.group(1) + "\n";
        return text.substring(0, m.start()) + quiz + m.group(2) + "\n" + m.group(3);
    }

    static String diagnostic(String text, int line, String tag) {
        String last = tag.length() <= 32 ? "@" + tag : "marcatore non valido";
        String position = "Ultimo marcatore alla riga " + line + " (" + last + "). ";
        Matcher token = TOKEN.matcher(text);
        if (token.find()) {
            if (token.find()) return "@FINE_LUMINA duplicato o citato nel testo. " + position +
                "Controlla che la chiusura compaia una sola volta alla fine della risposta.";
            return "@FINE_LUMINA presente ma fuori posizione. " + position +
                "Controlla gli a capo e l’ordine delle chiusure. Prova «Apri risposta da file» con il TXT originale.";
        }
        return "Risposta incompleta. Manca @FINE_LUMINA. " + position +
            "Recupera la risposta completa dal file o chiedi di rigenerare questo passaggio.";
    }
}

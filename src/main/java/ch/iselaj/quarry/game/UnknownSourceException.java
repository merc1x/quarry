package ch.iselaj.quarry.game;

import java.util.Collection;

/** The requested source name does not match any registered GameSource. */
public class UnknownSourceException extends RuntimeException {

    public UnknownSourceException(String source, Collection<String> known) {
        super("unknown source '" + source + "', expected one of " + known);
    }
}

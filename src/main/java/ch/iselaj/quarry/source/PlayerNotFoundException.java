package ch.iselaj.quarry.source;

/** The upstream platform has no player with this name, so there is nothing to import. */
public class PlayerNotFoundException extends RuntimeException {

    public PlayerNotFoundException(String source, String username) {
        super(source + " has no player called '" + username + "'");
    }
}

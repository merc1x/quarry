package ch.iselaj.quarry.game;

public class GameNotFoundException extends RuntimeException {

    public GameNotFoundException(Long id) {
        super("game " + id + " not found");
    }
}

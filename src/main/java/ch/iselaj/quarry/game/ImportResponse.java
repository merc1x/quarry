package ch.iselaj.quarry.game;

public record ImportResponse(String source, String username, int imported, int skipped) {
}

package ch.iselaj.quarry.source;

/**
 * An upstream platform kept answering 429 even after we backed off.
 * The caller should try again later rather than retry immediately.
 */
public class UpstreamRateLimitedException extends RuntimeException {

    public UpstreamRateLimitedException(String source) {
        super(source + " is rate limiting us, try again later");
    }
}

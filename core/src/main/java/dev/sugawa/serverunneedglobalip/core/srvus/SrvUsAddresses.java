package dev.sugawa.serverunneedglobalip.core.srvus;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Host names exposed through srv.us.
 *
 * @param hosts host names, at least one, in the order they are shown to players
 */
public record SrvUsAddresses(List<String> hosts) {
    /** Start of the line that lists the exposed addresses of port 1. */
    private static final String LINE_PREFIX = "1: ";

    /** Accepted URL. */
    private static final Pattern URL =
            Pattern.compile(
                    "https://([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.gh|\\.gl)?\\.srv\\.us)/");

    /** End of a host name with a GitHub user name. */
    private static final String GITHUB_SUFFIX = ".gh.srv.us";

    /** End of a host name with a GitLab user name. */
    private static final String GITLAB_SUFFIX = ".gl.srv.us";

    /**
     * Parses one line of the srv.us output. Returns empty if it is not the line with the exposed
     * addresses or has no usable URL.
     */
    static Optional<SrvUsAddresses> parse(String line) {
        if (!line.startsWith(LINE_PREFIX)) {
            return Optional.empty();
        }
        String[] urls = line.substring(LINE_PREFIX.length()).strip().split(", ");
        List<String> hosts =
                Stream.of(urls)
                        .map(URL::matcher)
                        .filter(Matcher::matches)
                        .map(url -> url.group(1))
                        .sorted(Comparator.comparingInt(SrvUsAddresses::guidanceOrder))
                        .toList();
        return hosts.isEmpty() ? Optional.empty() : Optional.of(new SrvUsAddresses(hosts));
    }

    /** Returns whether there is a host name with a GitHub or GitLab user name. */
    public boolean hasUserName() {
        return guidanceOrder(hosts.getFirst()) < 2;
    }

    /** Returns the display order. More readable names come first. */
    private static int guidanceOrder(String host) {
        if (host.endsWith(GITHUB_SUFFIX)) {
            return 0;
        }
        return host.endsWith(GITLAB_SUFFIX) ? 1 : 2;
    }
}

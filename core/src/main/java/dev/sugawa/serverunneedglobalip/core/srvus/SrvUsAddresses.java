package dev.sugawa.serverunneedglobalip.core.srvus;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * srv.usで公開したホスト名.
 *
 * @param hosts ホスト名. プレイヤーに案内する順で, 1つ以上ある
 */
public record SrvUsAddresses(List<String> hosts) {
    /** 1番のポートの公開先を並べた行の先頭. */
    private static final String LINE_PREFIX = "1: ";

    /** 受け取るURL. */
    private static final Pattern URL =
            Pattern.compile(
                    "https://([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.gh|\\.gl)?\\.srv\\.us)/");

    /** GitHubのユーザー名のホスト名の末尾. */
    private static final String GITHUB_SUFFIX = ".gh.srv.us";

    /** GitLabのユーザー名のホスト名の末尾. */
    private static final String GITLAB_SUFFIX = ".gl.srv.us";

    /** srv.usの出力の1行を読む. 公開先の行でないか, 使えるURLが無ければ空. */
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

    /** GitHubかGitLabのユーザー名のホスト名があるか. */
    public boolean hasUserName() {
        return guidanceOrder(hosts.getFirst()) < 2;
    }

    /** 案内する順. 読みやすいものを先にする. */
    private static int guidanceOrder(String host) {
        if (host.endsWith(GITHUB_SUFFIX)) {
            return 0;
        }
        return host.endsWith(GITLAB_SUFFIX) ? 1 : 2;
    }
}

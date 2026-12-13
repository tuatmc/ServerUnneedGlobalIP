package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** serverinfoの取得とNATチェックを同時に行う. どちらも, 呼び出したスレッドが中断されても最後まで続ける. */
final class ServerListing {
    /** 結果を使い回す時間. 一覧を続けて更新しても, Ntfyの送信制限に達しにくくする. */
    static final Duration REUSE = Duration.ofSeconds(10);

    /** NATチェックの結果は全サーバで共用する. */
    private static final String NAT_KEY = "nat";

    /** サーバごとのserverinfo. */
    private final RecentResults<String, ServerInfo> infos;

    /** NATチェックの結果. */
    private final RecentResults<String, InetSocketAddress> natChecks;

    ServerListing(LongSupplier nanoClock) {
        infos = new RecentResults<>("sug-list-serverinfo", REUSE, nanoClock);
        natChecks = new RecentResults<>("sug-list-nat", REUSE, nanoClock);
    }

    /** 同時に始め, 両方の終わりを待つ. serverinfoに失敗したら, NATチェックを待たずに例外を投げる. */
    ListedServer list(
            String server, Callable<ServerInfo> fetchInfo, Callable<InetSocketAddress> checkNat)
            throws SugException, IOException {
        Future<ServerInfo> info = infos.get(server, fetchInfo);
        Future<InetSocketAddress> nat = natChecks.get(NAT_KEY, checkNat);
        return awaitBoth(info, () -> nat);
    }

    /** serverinfoを取得できてから, NATチェックを始める. このModのサーバか分からない相手のために, STUNに問い合わせない. */
    ListedServer listAfterInfo(
            String server, Callable<ServerInfo> fetchInfo, Callable<InetSocketAddress> checkNat)
            throws SugException, IOException {
        Future<ServerInfo> info = infos.get(server, fetchInfo);
        return awaitBoth(info, () -> natChecks.get(NAT_KEY, checkNat));
    }

    /** serverinfoを待ってから, NATチェックを待つ. */
    private static ListedServer awaitBoth(
            Future<ServerInfo> info, Supplier<Future<InetSocketAddress>> nat)
            throws SugException, IOException {
        try {
            ServerInfo listed = resultOf(info);
            return new ListedServer(listed, failureOf(nat.get()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            InterruptedIOException interrupted = new InterruptedIOException("サーバの情報の取得が中断されました");
            interrupted.initCause(e);
            throw interrupted;
        }
    }

    /** 結果を待つ. 失敗していれば, その例外を投げる. */
    private static ServerInfo resultOf(Future<ServerInfo> info)
            throws SugException, IOException, InterruptedException {
        try {
            return info.get();
        } catch (ExecutionException e) {
            switch (e.getCause()) {
                case SugException cause -> throw cause;
                case IOException cause -> throw cause;
                case RuntimeException cause -> throw cause;
                default -> throw new IllegalStateException(e.getCause());
            }
        }
    }

    /** 終わるのを待ち, 失敗していればその理由を返す. */
    private static Optional<Exception> failureOf(Future<?> check) throws InterruptedException {
        try {
            check.get();
            return Optional.empty();
        } catch (ExecutionException e) {
            return Optional.of(e.getCause() instanceof Exception cause ? cause : e);
        }
    }
}

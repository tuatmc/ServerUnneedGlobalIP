package dev.sugawa.serverunneedglobalip.core.srvus;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** srv.usのshellの出力. 公開先の行だけを読み, 後は捨てる. SSHの受信のスレッドが書き, 切れると閉じる. */
final class ShellOutput extends OutputStream {
    /** 公開先の行が終わるまでに読む量の上限. */
    static final int MAX_BYTES = 1024;

    /** 読んでいる行. */
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();

    /** 公開したアドレス. 受け取れなければ空. */
    private final CompletableFuture<Optional<SrvUsAddresses>> addresses = new CompletableFuture<>();

    /** 閉じられたら終わる. */
    private final CompletableFuture<Void> closed = new CompletableFuture<>();

    /** 読んだ量. */
    private int received;

    /** 1バイトを読む. */
    @Override
    public void write(int value) {
        if (addresses.isDone()) {
            return;
        }
        received++;
        if (value == '\n') {
            SrvUsAddresses.parse(line.toString(StandardCharsets.ISO_8859_1))
                    .ifPresent(found -> addresses.complete(Optional.of(found)));
            line.reset();
        } else {
            line.write(value);
        }
        if (received == MAX_BYTES) {
            addresses.complete(Optional.empty());
        }
    }

    /** 待っているスレッドに, 切れたことを伝える. */
    @Override
    public void close() {
        addresses.complete(Optional.empty());
        closed.complete(null);
    }

    /** アドレスを受け取るまで, 最長でtimeoutだけ待つ. */
    SrvUsAddresses awaitAddresses(Duration timeout) throws SrvUsException {
        return addresses
                .completeOnTimeout(Optional.empty(), timeout.toNanos(), TimeUnit.NANOSECONDS)
                .join()
                .orElseThrow(() -> new SrvUsException("Did not receive the address from srv.us"));
    }

    /** 閉じられるまで待つ. */
    void awaitClosed() {
        closed.join();
    }
}

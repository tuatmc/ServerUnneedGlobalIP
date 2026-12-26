package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.InetSocketAddress;
import java.util.Optional;

/** Response to a Binding request. */
final class StunResponse {
    /** Value of the matching request. */
    private final TransactionId transactionId;

    /** Global address, or empty for an error response or an unusable response. */
    private final Optional<InetSocketAddress> mappedAddress;

    StunResponse(TransactionId transactionId, Optional<InetSocketAddress> mappedAddress) {
        this.transactionId = transactionId;
        this.mappedAddress = mappedAddress;
    }

    /** Returns the value of the matching request. */
    TransactionId transactionId() {
        return transactionId;
    }

    /** Returns the global address, or empty for an error response or an unusable response. */
    Optional<InetSocketAddress> mappedAddress() {
        return mappedAddress;
    }
}

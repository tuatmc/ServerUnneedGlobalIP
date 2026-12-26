package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * Response to a Binding request.
 *
 * @param transactionId value of the matching request
 * @param mappedAddress global address, or empty for an error response or an unusable response
 */
record StunResponse(TransactionId transactionId, Optional<InetSocketAddress> mappedAddress) {}

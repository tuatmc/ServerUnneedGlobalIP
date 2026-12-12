package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * Binding要求への応答.
 *
 * @param transactionId 対応する要求の値
 * @param mappedAddress グローバルアドレス. エラー応答か使えない応答なら空
 */
record StunResponse(TransactionId transactionId, Optional<InetSocketAddress> mappedAddress) {}

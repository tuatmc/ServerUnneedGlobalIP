package dev.sugawa.serverunneedglobalip.core.session;

import java.time.Duration;

/**
 * Settings of a session.
 *
 * @param helloTimeout total time limit for establishing the connection
 * @param helloCount number of HELLOs to send within the time limit
 * @param retransmitTimeout retransmission timeout
 * @param ackDelay time to wait after receiving DATA before sending an ACK
 */
public record SessionConfig(
        Duration helloTimeout, int helloCount, Duration retransmitTimeout, Duration ackDelay) {}

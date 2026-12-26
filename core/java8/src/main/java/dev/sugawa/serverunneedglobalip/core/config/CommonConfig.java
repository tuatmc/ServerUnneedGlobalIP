package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/**
 * Settings shared by the server and the client.
 *
 * @param stun1 address of STUN server 1
 * @param stun2 address of STUN server 2
 * @param checkTimeout timeout of the STUN check
 * @param helloTimeout timeout of the HELLO packets
 * @param helloCount number of HELLO packets to send
 * @param retransmitTimeout retransmission timeout
 * @param ackDelay time to wait before sending an ACK packet
 */
public record CommonConfig(
        String stun1,
        String stun2,
        Duration checkTimeout,
        Duration helloTimeout,
        int helloCount,
        Duration retransmitTimeout,
        Duration ackDelay) {}

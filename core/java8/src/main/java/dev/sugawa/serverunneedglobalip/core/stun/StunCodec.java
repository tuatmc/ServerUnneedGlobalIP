package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Reader and writer of the Binding messages of RFC 8489. */
final class StunCodec {
    /** Header length. */
    private static final int HEADER_SIZE = 20;

    /** Fixed value that identifies STUN. */
    private static final int MAGIC_COOKIE = 0x2112A442;

    /** Binding request. */
    private static final short BINDING_REQUEST = 0x0001;

    /** Binding success response. */
    private static final short BINDING_SUCCESS = 0x0101;

    /** Binding error response. */
    private static final short BINDING_ERROR = 0x0111;

    /** XOR-MAPPED-ADDRESS attribute. */
    private static final int XOR_MAPPED_ADDRESS = 0x0020;

    /** Length of an IPv4 XOR-MAPPED-ADDRESS. */
    private static final int IPV4_ADDRESS_SIZE = 8;

    /** Address family for IPv4. */
    private static final byte IPV4_FAMILY = 0x01;

    /** Attributes from this value up can be ignored even if they are unknown. */
    private static final int FIRST_OPTIONAL_ATTRIBUTE = 0x8000;

    /**
     * Comprehension-required attributes in Section 18.3 of RFC 8489, including those reserved from
     * RFC 3489.
     */
    private static final Set<Integer> KNOWN_REQUIRED_ATTRIBUTES =
            Collections.unmodifiableSet(
                    new HashSet<>(
                            Arrays.asList(
                                    0x0000,
                                    0x0001,
                                    0x0002,
                                    0x0003,
                                    0x0004,
                                    0x0005,
                                    0x0006,
                                    0x0007,
                                    0x0008,
                                    0x0009,
                                    0x000A,
                                    0x000B,
                                    0x0014,
                                    0x0015,
                                    0x001C,
                                    0x001D,
                                    0x001E,
                                    XOR_MAPPED_ADDRESS)));

    private StunCodec() {}

    /** Creates a Binding request without attributes. */
    static ByteBuffer encodeRequest(TransactionId id) {
        ByteBuffer request =
                ByteBuffer.allocate(HEADER_SIZE)
                        .putShort(BINDING_REQUEST)
                        .putShort((short) 0)
                        .putInt(MAGIC_COOKIE)
                        .putInt(id.high())
                        .putLong(id.low());
        request.flip();
        return request;
    }

    /** Reads a Binding response. Returns empty if it is not a response or is broken. */
    static Optional<StunResponse> decodeResponse(ByteBuffer data) {
        ByteBuffer message = data.slice();
        if (!hasResponseHeader(message)) {
            return Optional.empty();
        }
        TransactionId id = new TransactionId(message.getInt(8), message.getLong(12));
        if (message.getShort(0) == BINDING_ERROR) {
            return Optional.of(new StunResponse(id, Optional.empty()));
        }
        message.position(HEADER_SIZE);
        return readAttributes(message)
                .map(attributes -> new StunResponse(id, mappedAddress(attributes)));
    }

    /** Returns whether the type, length, and fixed value are valid for a response. */
    private static boolean hasResponseHeader(ByteBuffer message) {
        if (message.remaining() < HEADER_SIZE || message.getInt(4) != MAGIC_COOKIE) {
            return false;
        }
        short type = message.getShort(0);
        int length = Short.toUnsignedInt(message.getShort(2));
        return (type == BINDING_SUCCESS || type == BINDING_ERROR)
                && length % 4 == 0
                && length == message.remaining() - HEADER_SIZE;
    }

    /** Collects the first attribute of each type. Returns empty if a length does not fit. */
    private static Optional<Map<Integer, ByteBuffer>> readAttributes(ByteBuffer body) {
        Map<Integer, ByteBuffer> attributes = new HashMap<>();
        while (body.hasRemaining()) {
            int type = Short.toUnsignedInt(body.getShort());
            int length = Short.toUnsignedInt(body.getShort());
            int paddedLength = (length + 3) & ~3;
            if (paddedLength > body.remaining()) {
                return Optional.empty();
            }
            attributes.putIfAbsent(type, firstBytes(body, length));
            body.position(body.position() + paddedLength);
        }
        return Optional.of(attributes);
    }

    /** Returns the given number of bytes from the position, without moving the position. */
    private static ByteBuffer firstBytes(ByteBuffer data, int size) {
        ByteBuffer range = data.duplicate();
        range.limit(range.position() + size);
        return range.slice();
    }

    /**
     * Returns the IPv4 address in XOR-MAPPED-ADDRESS. Empty if it is missing or there is an unknown
     * comprehension-required attribute.
     */
    private static Optional<InetSocketAddress> mappedAddress(Map<Integer, ByteBuffer> attributes) {
        ByteBuffer value = attributes.get(XOR_MAPPED_ADDRESS);
        if (value == null
                || hasUnknownRequired(attributes.keySet())
                || value.remaining() != IPV4_ADDRESS_SIZE
                || value.get(1) != IPV4_FAMILY) {
            return Optional.empty();
        }
        int port = Short.toUnsignedInt(value.getShort(2)) ^ (MAGIC_COOKIE >>> 16);
        return Optional.of(new InetSocketAddress(ipv4(value.getInt(4) ^ MAGIC_COOKIE), port));
    }

    /** Returns whether there is an unknown comprehension-required attribute. */
    private static boolean hasUnknownRequired(Set<Integer> types) {
        return types.stream()
                .anyMatch(type ->
                        type < FIRST_OPTIONAL_ATTRIBUTE
                                && !KNOWN_REQUIRED_ATTRIBUTES.contains(type));
    }

    /** Converts a 32-bit value to an IPv4 address. */
    private static InetAddress ipv4(int bits) {
        try {
            return InetAddress.getByAddress(ByteBuffer.allocate(4).putInt(bits).array());
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }
}

package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** RFC 8489のBindingのメッセージを読み書きする. */
final class StunCodec {
    /** ヘッダの長さ. */
    private static final int HEADER_SIZE = 20;

    /** STUNを見分ける固定値. */
    private static final int MAGIC_COOKIE = 0x2112A442;

    /** Binding要求. */
    private static final short BINDING_REQUEST = 0x0001;

    /** Bindingの成功応答. */
    private static final short BINDING_SUCCESS = 0x0101;

    /** Bindingのエラー応答. */
    private static final short BINDING_ERROR = 0x0111;

    /** XOR-MAPPED-ADDRESS属性. */
    private static final int XOR_MAPPED_ADDRESS = 0x0020;

    /** IPv4のXOR-MAPPED-ADDRESSの長さ. */
    private static final int IPV4_ADDRESS_SIZE = 8;

    /** IPv4を表すアドレスファミリ. */
    private static final byte IPV4_FAMILY = 0x01;

    /** これ以上の属性は知らなくても無視できる. */
    private static final int FIRST_OPTIONAL_ATTRIBUTE = 0x8000;

    /** RFC 8489 18.3節にある, 理解が必須の属性. RFC 3489の予約済みのものを含む. */
    private static final Set<Integer> KNOWN_REQUIRED_ATTRIBUTES =
            Set.of(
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
                    XOR_MAPPED_ADDRESS);

    private StunCodec() {}

    /** 属性の無いBinding要求を作る. */
    static ByteBuffer encodeRequest(TransactionId id) {
        return ByteBuffer.allocate(HEADER_SIZE)
                .putShort(BINDING_REQUEST)
                .putShort((short) 0)
                .putInt(MAGIC_COOKIE)
                .putInt(id.high())
                .putLong(id.low())
                .flip();
    }

    /** Bindingの応答を読む. 応答でないか壊れていれば空. */
    static Optional<StunResponse> decodeResponse(ByteBuffer data) {
        ByteBuffer message = data.slice();
        if (!hasResponseHeader(message)) {
            return Optional.empty();
        }
        TransactionId id = new TransactionId(message.getInt(8), message.getLong(12));
        if (message.getShort(0) == BINDING_ERROR) {
            return Optional.of(new StunResponse(id, Optional.empty()));
        }
        return readAttributes(message.position(HEADER_SIZE).slice())
                .map(attributes -> new StunResponse(id, mappedAddress(attributes)));
    }

    /** 種別, 長さ, 固定値が応答として正しいか. */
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

    /** 種別ごとに最初の属性を集める. 長さが合わなければ空. */
    private static Optional<Map<Integer, ByteBuffer>> readAttributes(ByteBuffer body) {
        Map<Integer, ByteBuffer> attributes = new HashMap<>();
        while (body.hasRemaining()) {
            int type = Short.toUnsignedInt(body.getShort());
            int length = Short.toUnsignedInt(body.getShort());
            int paddedLength = (length + 3) & ~3;
            if (paddedLength > body.remaining()) {
                return Optional.empty();
            }
            attributes.putIfAbsent(type, body.slice(body.position(), length));
            body.position(body.position() + paddedLength);
        }
        return Optional.of(attributes);
    }

    /** XOR-MAPPED-ADDRESSのIPv4アドレスを得る. 無いか, 知らない必須の属性があれば空. */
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

    /** 理解が必須なのに知らない属性があるか. */
    private static boolean hasUnknownRequired(Set<Integer> types) {
        return types.stream()
                .anyMatch(type ->
                        type < FIRST_OPTIONAL_ATTRIBUTE
                                && !KNOWN_REQUIRED_ATTRIBUTES.contains(type));
    }

    /** 32bitの値をIPv4アドレスにする. */
    private static InetAddress ipv4(int bits) {
        try {
            return InetAddress.getByAddress(ByteBuffer.allocate(4).putInt(bits).array());
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }
}

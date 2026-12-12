package dev.sugawa.serverunneedglobalip.core.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigManagerTest {
    private final Map<String, Object> values = new HashMap<>();
    private final ConfigManager manager =
            new ConfigManager(
                    new ConfigProvider() {
                        @Override
                        @SuppressWarnings("unchecked")
                        public <T> T get(ConfigItem<T> item) {
                            return (T) values.get(item.name());
                        }
                    });

    @Test
    void defaultsAreReadForAllItems() throws InvalidConfigException {
        CommonConfig common = manager.common();
        ServerConfig server = manager.server();

        assertEquals(13, ConfigItem.all().size());
        assertEquals("stun.l.google.com:19302", common.stun1());
        assertEquals(Duration.ofMillis(100), common.ackDelay());
        assertEquals(3, common.helloCount());
        assertEquals("", server.topic());
        assertEquals(Duration.ofHours(10), server.serverinfoInterval());
        assertEquals(8080, server.sugPort());
    }

    @ParameterizedTest
    @CsvSource({
        "TOPIC,aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "TOPIC,bad topic",
        "Mode,HTTP",
        "Mode,other",
        "SERVER_IP,300.1.1.1",
        "SERVERINFO_INTERVAL,12h",
        "SERVERINFO_INTERVAL,0s",
        "SERVERINFO_INTERVAL,abc",
    })
    void invalidServerValuesAreRejectedWithNameAndValue(String name, String value) {
        values.put(name, value);

        InvalidConfigException e = assertThrows(InvalidConfigException.class, manager::server);

        assertTrue(e.getMessage().contains(name) && e.getMessage().contains(value));
    }

    @ParameterizedTest
    @CsvSource({
        "STUN1,example.com",
        "STUN2,example.com:70000",
        "CHECK_TIMEOUT,5",
        "ACK_DELAY,-1ms",
    })
    void invalidCommonValuesAreRejected(String name, String value) {
        values.put(name, value);

        InvalidConfigException e = assertThrows(InvalidConfigException.class, manager::common);

        assertTrue(e.getMessage().contains(name) && e.getMessage().contains(value));
    }

    @Test
    void numbersOutOfRangeAndWrongTypesAreRejected() {
        values.put("HELLO_COUNT", 0);
        assertThrows(InvalidConfigException.class, manager::common);
        values.put("HELLO_COUNT", "3");
        assertThrows(InvalidConfigException.class, manager::common);
        values.clear();
        values.put("HTTP_PORT", 65536);
        assertThrows(InvalidConfigException.class, manager::server);
    }

    @Test
    void topicOf43CharactersIsAccepted() throws InvalidConfigException {
        values.put("TOPIC", "a".repeat(43));

        assertEquals(43, manager.server().topic().length());
    }
}

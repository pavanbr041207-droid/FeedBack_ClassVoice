package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;

import com.classvoice.web.TransientStore;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TransientStoreTest {

    @Test
    void keepsAndReturnsAValueByKey() {
        TransientStore store = new TransientStore();
        Map<String, String> value = Map.of("a", "b");
        String key = store.put(value);
        assertThat(store.get(key)).isSameAs(value);
    }

    @Test
    void unknownOrWrongTypedKeysGiveNothing() {
        TransientStore store = new TransientStore();
        assertThat(store.get(null)).isNull();
        assertThat(store.get(42)).isNull();
        assertThat(store.get("no-such-key")).isNull();
    }

    @Test
    void removeForgetsTheValue() {
        TransientStore store = new TransientStore();
        String key = store.put("secret");
        store.remove(key);
        assertThat(store.get(key)).isNull();
        store.remove(null);
    }

    @Test
    void eachPutGetsItsOwnKey() {
        TransientStore store = new TransientStore();
        assertThat(store.put("x")).isNotEqualTo(store.put("x"));
    }
}

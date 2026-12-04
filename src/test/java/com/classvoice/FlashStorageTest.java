package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;

import com.classvoice.web.MemoryFlashMapManager;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.servlet.FlashMap;

/** One-time passwords shown after a redirect must live in memory, never inside the HTTP session. */
class FlashStorageTest {

    @Test
    void flashValuesSurviveOneRedirectWithoutTouchingTheSession() {
        MemoryFlashMapManager manager = new MemoryFlashMapManager();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/target");
        request.setSession(new MockHttpSession());
        MockHttpServletResponse response = new MockHttpServletResponse();

        FlashMap flash = new FlashMap();
        flash.put("cred", "one-time-secret");
        flash.setTargetRequestPath("/target");
        manager.saveOutputFlashMap(flash, request, response);

        assertThat(Collections.list(request.getSession().getAttributeNames())).isEmpty();

        FlashMap received = manager.retrieveAndUpdate(request, response);
        assertThat((Object) received).isNotNull();
        assertThat(received.get("cred")).isEqualTo("one-time-secret");
        assertThat((Object) manager.retrieveAndUpdate(request, response)).isNull();
    }
}

package dev.scoutcode.android

import dev.scoutcode.android.api.Sse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SseTest {
    @Test
    fun readsDataLines() {
        assertEquals("{\"a\":1}", Sse.data("data: {\"a\":1}\n"))
        assertEquals("{\"a\":1}", Sse.data("data:{\"a\":1}\r\n"))
    }

    @Test
    fun skipsEverythingElse() {
        assertNull(Sse.data(""))
        assertNull(Sse.data(": keep-alive"))
        assertNull(Sse.data("event: message"))
        assertNull(Sse.data("data: [DONE]"))
        assertNull(Sse.data("data:"))
    }
}

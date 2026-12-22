package id.my.f1zz.ruangkatha.core.common

import org.junit.Assert.assertSame
import org.junit.Test
import kotlinx.coroutines.Dispatchers

class DefaultAppDispatchersTest {

    @Test
    fun `default dispatcher is Dispatchers Default`() {
        assertSame(Dispatchers.Default, DefaultAppDispatchers.default)
    }

    @Test
    fun `io dispatcher is Dispatchers IO`() {
        assertSame(Dispatchers.IO, DefaultAppDispatchers.io)
    }
}

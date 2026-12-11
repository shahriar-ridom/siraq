package app.wakt.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class InviteCodeTest {
    @Test fun `plain codes are upper-cased`() = assertEquals("37CD006D", SquadSync.normalizeCode(" 37cd006d "))
    @Test fun `deep link yields its code`() = assertEquals("37CD006D", SquadSync.normalizeCode("wakt://join/37CD006D"))
    @Test fun `pasted invite message yields its code`() = assertEquals(
        "37CD006D",
        SquadSync.normalizeCode("Join my squad \"Masjid\" on Wakt.\nInvite code: 37CD006D\nwakt://join/37CD006D"),
    )
    @Test fun `spaced code is joined`() = assertEquals("37CD006D", SquadSync.normalizeCode("37CD 006D"))
}

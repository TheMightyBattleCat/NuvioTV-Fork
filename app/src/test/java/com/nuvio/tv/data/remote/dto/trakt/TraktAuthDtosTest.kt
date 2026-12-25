package com.nuvio.tv.data.remote.dto.trakt

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TraktAuthDtosTest {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    @Test
    fun `an app without a client secret leaves the field out`() {
        val token = moshi.adapter(TraktDeviceTokenRequestDto::class.java)
            .toJson(TraktDeviceTokenRequestDto(code = "c", clientId = "id", clientSecret = null))
        assertEquals("""{"code":"c","client_id":"id"}""", token)

        val refresh = moshi.adapter(TraktRefreshTokenRequestDto::class.java)
            .toJson(TraktRefreshTokenRequestDto(refreshToken = "r", clientId = "id", clientSecret = null, redirectUri = "u"))
        assertFalse(refresh.contains("client_secret"))
    }

    @Test
    fun `an app with a client secret still sends it`() {
        assertEquals(
            """{"code":"c","client_id":"id","client_secret":"s"}""",
            moshi.adapter(TraktDeviceTokenRequestDto::class.java)
                .toJson(TraktDeviceTokenRequestDto(code = "c", clientId = "id", clientSecret = "s"))
        )
    }
}

package com.stockify.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ItemFormTest {
    private val telur = ItemForm("Telur", 4, "egg", isPersonal = false, quantity = 3, unit = "butir", lowThreshold = 2)
    private val sabun = ItemForm("Sabun", 3, "smile", isPersonal = false)

    @Test
    fun `barang baru - status hanya dikirim jika tidak dilacak`() {
        assertEquals(
            """{"name":"Telur","categoryId":4,"iconKey":"egg","isPersonal":false,"quantity":3,"unit":"butir","lowThreshold":2}""",
            telur.toCreateBody().toString(),
        )
        assertEquals(
            """{"name":"Sabun","categoryId":3,"iconKey":"smile","isPersonal":false,"quantity":null,"unit":null,"lowThreshold":null,"status":"aman"}""",
            sabun.toCreateBody().toString(),
        )
    }

    @Test
    fun `edit - hanya yang berubah, jadi jumlah tidak ikut tertimpa`() {
        assertEquals("""{"name":"Telur Ayam"}""", telur.copy(name = "Telur Ayam").toUpdateBody(telur).toString())
        assertEquals("{}", telur.toUpdateBody(telur).toString())
    }

    @Test
    fun `edit - mematikan pelacakan mengirim ketiganya null, mengaktifkan mengirim ketiganya`() {
        assertEquals(
            """{"quantity":null,"unit":null,"lowThreshold":null}""",
            telur.copy(quantity = null, unit = null, lowThreshold = null).toUpdateBody(telur).toString(),
        )
        assertEquals(
            """{"quantity":0,"unit":"botol","lowThreshold":0}""",
            sabun.copy(quantity = 0, unit = "botol", lowThreshold = 0).toUpdateBody(sabun).toString(),
        )
    }
}

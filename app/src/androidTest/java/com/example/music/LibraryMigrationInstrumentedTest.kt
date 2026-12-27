package com.example.music

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.music.data.MusicDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryMigrationInstrumentedTest {
    @Test
    fun openDatabaseKeepsSchemaVersion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = MusicDatabase.get(context)
        assertEquals(4, db.openHelper.readableDatabase.version)
    }
}

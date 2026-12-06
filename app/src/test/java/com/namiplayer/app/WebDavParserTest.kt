package com.namiplayer.app

import com.namiplayer.app.data.repository.WebDavXmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavParserTest {

    @Test
    fun parsesPropfindXmlDirectoryAndVideoEntries() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/movies/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/movies/Anime/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/movies/One%20Piece%20Film.mkv</D:href>
                <D:propstat>
                  <D:prop>
                    <D:resourcetype/>
                    <D:getcontentlength>4294967296</D:getcontentlength>
                    <D:getcontenttype>video/x-matroska</D:getcontenttype>
                  </D:prop>
                </D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val entries = WebDavXmlParser.parsePropfind(xml, "http://192.168.1.50:5005/movies/")
        assertEquals(2, entries.size)
        // Directories sorted first
        assertTrue(entries[0].isDirectory)
        assertEquals("Anime", entries[0].name)
        assertEquals("http://192.168.1.50:5005/movies/Anime/", entries[0].fullUrl)

        assertFalse(entries[1].isDirectory)
        assertEquals("One Piece Film.mkv", entries[1].name)
        assertEquals(4294967296L, entries[1].sizeBytes)
        assertEquals("video/x-matroska", entries[1].mimeType)
    }
}

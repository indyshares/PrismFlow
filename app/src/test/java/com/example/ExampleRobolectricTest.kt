package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.SourcePlatform
import com.example.engine.OpenSourceSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PrismFlow", appName)
    }

    @Test
    fun openSourceSearchParsesAllPlatformJsonPayloadsAccurately() {
        val ytJson = """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "videoRenderer": {
                                  "videoId": "yt_123",
                                  "title": {"runs": [{"text": "Acoustic Session"}]},
                                  "ownerText": {"runs": [{"text": "Studio Channel"}]},
                                  "lengthText": {"simpleText": "4:12"},
                                  "shortViewCountText": {"simpleText": "1.2M views"},
                                  "thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/yt_123/hqdefault.jpg"}]}
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val yt = OpenSourceSearchEngine.parseYouTubeSearchJson(ytJson, 10, asMusic = false)
        assertEquals(1, yt.size)
        assertEquals("https://www.youtube.com/watch?v=yt_123", yt[0].url)
        assertEquals("Acoustic Session", yt[0].title)
        assertEquals(252L, yt[0].durationSec)
        assertEquals(SourcePlatform.YOUTUBE, yt[0].platform)

        val ytmJson = """
            {
              "contents": {
                "tabbedSearchResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "musicShelfRenderer": {
                                  "contents": [
                                    {
                                      "musicResponsiveListItemRenderer": {
                                        "playlistItemData": {"videoId": "ytm_999"},
                                        "flexColumns": [
                                          {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Midnight Jazz"}]}}},
                                          {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Song • Jazz Trio • 3:30"}]}}}
                                        ],
                                        "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://lh3.googleusercontent.com/cover.jpg"}]}}}
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val ytm = OpenSourceSearchEngine.parseYouTubeMusicSearchJson(ytmJson, 10)
        assertEquals(1, ytm.size)
        assertEquals("https://music.youtube.com/watch?v=ytm_999", ytm[0].url)
        assertEquals("Midnight Jazz", ytm[0].title)
        assertEquals("Jazz Trio", ytm[0].uploader)
        assertEquals(210L, ytm[0].durationSec)
        assertEquals(SourcePlatform.YOUTUBE, ytm[0].platform)

        val scJson = """
            {
              "collection": [
                {
                  "id": 42,
                  "title": "Chillhop Tape",
                  "permalink_url": "https://soundcloud.com/artist/chillhop-tape",
                  "duration": 185000,
                  "playback_count": 45200,
                  "artwork_url": "https://i1.sndcdn.com/artworks-123-large.jpg",
                  "user": {"username": "LoFi Beats"}
                }
              ]
            }
        """.trimIndent()
        val sc = OpenSourceSearchEngine.parseSoundCloudSearchJson(scJson, 10)
        assertEquals(1, sc.size)
        assertEquals("https://soundcloud.com/artist/chillhop-tape", sc[0].url)
        assertEquals(185L, sc[0].durationSec)
        assertEquals(SourcePlatform.SOUNDCLOUD, sc[0].platform)
        assertEquals("https://i1.sndcdn.com/artworks-123-t500x500.jpg", sc[0].thumbnailUrl)

        val biliJson = """
            {
              "code": 0,
              "data": {
                "result": [
                  {
                    "bvid": "BV1xx411c7mD",
                    "title": "<em class=\"keyword\">Synthwave</em> Mix",
                    "author": "BiliCreator",
                    "duration": "12:05",
                    "pic": "//i0.hdslb.com/bfs/archive/test.jpg",
                    "play": 120500
                  }
                ]
              }
            }
        """.trimIndent()
        val bili = OpenSourceSearchEngine.parseBilibiliSearchJson(biliJson, 10)
        assertEquals(1, bili.size)
        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD", bili[0].url)
        assertEquals("Synthwave Mix", bili[0].title)
        assertEquals("https://i0.hdslb.com/bfs/archive/test.jpg", bili[0].thumbnailUrl)
        assertEquals(725L, bili[0].durationSec)
        assertEquals(SourcePlatform.BILIBILI, bili[0].platform)

        val ptJson = """
            {
              "data": [
                {
                  "uuid": "pt-uuid-1",
                  "name": "Open Source Synth Demo",
                  "url": "https://peertube.example.org/w/abc",
                  "duration": 95,
                  "views": 840,
                  "thumbnailUrl": "https://peertube.example.org/thumb.jpg",
                  "channel": {"displayName": "Libre Audio"}
                }
              ]
            }
        """.trimIndent()
        val pt = OpenSourceSearchEngine.parsePeerTubeSearchJson(ptJson, 10)
        assertEquals(1, pt.size)
        assertEquals("https://peertube.example.org/w/abc", pt[0].url)
        assertEquals("Libre Audio", pt[0].uploader)
        assertEquals(95L, pt[0].durationSec)
        assertEquals(SourcePlatform.PEERTUBE, pt[0].platform)

        val archiveJson = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "public-domain-concert-1960",
                    "title": ["Public Domain Concert"],
                    "creator": "Archive Ensemble",
                    "downloads": 3200
                  }
                ]
              }
            }
        """.trimIndent()
        val archive = OpenSourceSearchEngine.parseArchiveSearchJson(archiveJson, 10)
        assertEquals(1, archive.size)
        assertEquals("https://archive.org/details/public-domain-concert-1960", archive[0].url)
        assertEquals("Public Domain Concert", archive[0].title)
        assertEquals("Archive Ensemble", archive[0].uploader)
        assertEquals(SourcePlatform.ARCHIVE, archive[0].platform)
    }

    @Test
    fun folderPlaybackQueueBuildsSameFolderPlaylistAndMediaMetadataInOrder() {
        val folderA = com.example.data.db.LibraryFolderEntity(id = 10L, name = "Roadtrip Mix")
        val folderB = com.example.data.db.LibraryFolderEntity(id = 20L, name = "Other Folder")

        val track1 = com.example.data.db.DownloadEntity(
            id = 1L,
            url = "https://example.com/a",
            title = "Alpha Song",
            uploader = "Artist A",
            folderId = 10L,
            statusName = com.example.data.model.DownloadStatus.COMPLETED.name,
            outputFilePath = "/tmp/alpha.mp3",
            thumbnailUrl = "https://example.com/a.jpg",
            updatedAt = 100L
        )
        val track2 = com.example.data.db.DownloadEntity(
            id = 2L,
            url = "https://example.com/b",
            title = "Beta Video",
            uploader = "Creator B",
            folderId = 10L,
            statusName = com.example.data.model.DownloadStatus.COMPLETED.name,
            outputFilePath = "/tmp/beta.mp4",
            updatedAt = 200L
        )
        val midiInSameFolder = com.example.data.db.DownloadEntity(
            id = 3L,
            url = "https://example.com/c",
            title = "Gamma MIDI",
            folderId = 10L,
            statusName = com.example.data.model.DownloadStatus.COMPLETED.name,
            outputFilePath = "/tmp/gamma.mid",
            updatedAt = 300L
        )
        val otherFolderTrack = com.example.data.db.DownloadEntity(
            id = 4L,
            url = "https://example.com/d",
            title = "Other Track",
            folderId = 20L,
            statusName = com.example.data.model.DownloadStatus.COMPLETED.name,
            outputFilePath = "/tmp/other.mp3",
            updatedAt = 400L
        )
        val queuedNotDone = com.example.data.db.DownloadEntity(
            id = 5L,
            url = "https://example.com/e",
            title = "Still Downloading",
            folderId = 10L,
            statusName = com.example.data.model.DownloadStatus.DOWNLOADING.name,
            updatedAt = 500L
        )

        val result = com.example.engine.FolderPlaybackQueue.build(
            clickedItem = track2,
            completedItems = listOf(track1, track2, midiInSameFolder, otherFolderTrack, queuedNotDone),
            folders = listOf(folderA, folderB),
            sortField = com.example.ui.LibrarySortField.NAME_ASC,
            rootFolderName = "PrismFlow"
        )

        assertEquals("Roadtrip Mix", result.folderName)
        assertEquals(listOf(1L, 2L), result.items.map { it.id })
        assertEquals(1, result.startIndex)

        val mediaItems = com.example.engine.FolderPlaybackQueue.toMediaItems(result.items, result.folderName)
        assertEquals(2, mediaItems.size)
        assertEquals("1", mediaItems[0].mediaId)
        assertEquals("Alpha Song", mediaItems[0].mediaMetadata.title.toString())
        assertEquals("Artist A", mediaItems[0].mediaMetadata.artist.toString())
        assertEquals("Roadtrip Mix", mediaItems[0].mediaMetadata.albumTitle.toString())
        assertEquals("Beta Video", mediaItems[1].mediaMetadata.title.toString())
    }
}

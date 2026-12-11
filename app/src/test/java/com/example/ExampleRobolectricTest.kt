package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.model.DownloadStatus
import com.example.model.VideoPlatform
import com.example.network.UrlAnalyzer
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ClipVault", appName)
  }

  @Test
  fun `url analyzer identifies platforms and validates urls`() {
    assertTrue(UrlAnalyzer.isValidHttpUrl("https://example.com/video.mp4"))
    assertFalse(UrlAnalyzer.isValidHttpUrl("not a url"))
    assertEquals(
      VideoPlatform.YOUTUBE,
      UrlAnalyzer.identifyPlatform("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
    assertEquals(
      VideoPlatform.ARCHIVE_ORG,
      UrlAnalyzer.identifyPlatform("https://archive.org/details/Popeye_forPresident"),
    )
    assertEquals(
      VideoPlatform.DIRECT_MEDIA,
      UrlAnalyzer.identifyPlatform("https://cdn.example.com/sample/movie.mp4"),
    )
  }

  @Test
  fun `format utils formats sizes and durations`() {
    assertEquals("1.0 MB", FormatUtils.formatBytes(1024L * 1024L))
    assertEquals("01:05", FormatUtils.formatDuration(65_000L))
    assertEquals("1:01:05", FormatUtils.formatDuration(3665_000L))
  }

  @Test
  fun `room dao inserts updates progress and marks completed`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    try {
      val dao = db.downloadDao()
      val entity =
        DownloadEntity(
          id = "task-1",
          url = "https://example.com/video.mp4",
          sourceUrl = "https://example.com/video.mp4",
          title = "Sample Clip",
          thumbnail = null,
          resolution = "720P",
          format = "MP4",
          sourcePlatform = "Direct MP4",
          durationMs = 12000L,
          fileSize = 10_000_000L,
          downloadedBytes = 0L,
          progress = 0,
          downloadSpeed = 0L,
          etaSeconds = -1L,
          status = DownloadStatus.QUEUED,
          filePath = null,
          partialFilePath = "/tmp/task-1.part",
          supportsResume = true,
        )
      dao.insert(entity)

      val activeBefore = dao.observeActiveDownloads().first()
      assertEquals(1, activeBefore.size)

      dao.updateProgress("task-1", 5_000_000L, 10_000_000L, 50, 1_000_000L, 5L, true)
      val mid = dao.getById("task-1")
      assertNotNull(mid)
      assertEquals(50, mid?.progress)

      dao.markCompleted("task-1", 10_000_000L, "content://media/external/video/media/42", 12345L)
      val activeAfter = dao.observeActiveDownloads().first()
      val completedAfter = dao.observeCompletedDownloads().first()
      assertEquals(0, activeAfter.size)
      assertEquals(1, completedAfter.size)
      assertEquals(DownloadStatus.COMPLETED, completedAfter.first().status)
    } finally {
      db.close()
    }
  }
}

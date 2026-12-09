package ph.mabinay.mabigo.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateCheckTest {
    private val info = AppUpdateInfo(latestVersionCode = 6, latestVersionName = "1.1.0", minVersionCode = 5, downloadUrl = "https://site/download/passenger?v=6", notes = "Faster map")

    @Test fun `older than the required version must update`() {
        assertEquals(AppUpdateStatus.Required("1.1.0", info.downloadUrl, "Faster map"), AppUpdateCheck.status(info, currentVersionCode = 4))
    }

    @Test fun `between required and latest is only offered`() {
        assertEquals(AppUpdateStatus.Available(info), AppUpdateCheck.status(info, currentVersionCode = 5))
    }

    @Test fun `the latest version or none published is up to date`() {
        assertEquals(AppUpdateStatus.UpToDate, AppUpdateCheck.status(info, currentVersionCode = 6))
        assertEquals(AppUpdateStatus.UpToDate, AppUpdateCheck.status(null, currentVersionCode = 1))
    }

    @Test fun `a 426 from the server forces the update even before the config refreshed`() {
        val status = AppUpdateCheck.status(null, 6, forcedDownloadUrl = "", fallbackDownloadUrl = "https://site/download/driver")
        assertEquals(AppUpdateStatus.Required(null, "https://site/download/driver", null), status)
    }

    @Test fun `download page comes from the API address`() {
        assertEquals("https://mabigo.eajwebdev.com/download/driver", AppUpdateCheck.downloadPage("https://mabigo.eajwebdev.com/api/v1/", AppVariant.Driver))
    }
}

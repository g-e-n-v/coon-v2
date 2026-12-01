package app.coon.feature.settings.data.datasource.system

import android.os.LocaleList
import android.util.Log
import java.util.Locale

class AndroidLocaleDataSource {
    fun currentTag(): String = LocaleList.getDefault().get(0).toLanguageTag()

    fun setSystemLanguage(tag: String): Boolean =
        try {
            val picker = Class.forName("com.android.internal.app.LocalePicker")
            val update = picker.getMethod("updateLocales", LocaleList::class.java)
            update.invoke(null, LocaleList(Locale.forLanguageTag(tag)))
            true
        } catch (error: Exception) {
            Log.e(TAG, "updateLocales $tag failed", error)
            false
        }

    private companion object {
        const val TAG = "CoonSettings"
    }
}

package com.mskaraoglu.passwordvault.autofill

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import com.mskaraoglu.passwordvault.R
import com.mskaraoglu.passwordvault.data.database.dao.PlatformDao
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.repository.PlatformRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AutofillEntryPoint {
    fun platformDao(): PlatformDao
    fun platformRepository(): PlatformRepository
}

/**
 * Android Sistem Otomatik Doldurma Servisi (AutofillService – API 26+).
 *
 * GÜVENLİK MİMARİSİ:
 * - Hiçbir şifre biyometrik veya Ana PIN doğrulaması olmadan hedef uygulamaya verilmez.
 * - Her öneri Dataset'i, AutofillAuthActivity üzerinden kimlik doğrulamalı (setAuthentication) çalışır.
 * - Öneri baloncuklarında şifre asla gösterilmez; yalnızca platform adı ve ipucu yer alır.
 */
class VaultAutofillService : AutofillService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback
    ) {
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess(null)
            return
        }

        val parsed = AutofillFieldParser.parse(structure)
        // Kendi uygulamamızın içine autofill önerisi gösterme
        if (!parsed.hasFillableFields || parsed.packageName == packageName) {
            callback.onSuccess(null)
            return
        }

        val job = serviceScope.launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    AutofillEntryPoint::class.java
                )
                val allPlatforms = entryPoint.platformDao().getAllPlatforms().first()
                val token = AutofillFieldParser.extractSearchToken(parsed.webDomain, parsed.packageName)

                val matched = if (token.length >= 2) {
                    allPlatforms.filter { entity ->
                        entity.platformName.lowercase().contains(token) ||
                            entity.website.lowercase().contains(token) ||
                            (!parsed.webDomain.isNullOrBlank() &&
                                entity.website.lowercase().contains(parsed.webDomain.lowercase()))
                    }.take(3)
                } else {
                    emptyList()
                }

                val responseBuilder = FillResponse.Builder()
                var requestCodeSeed = 1000

                // Eşleşen platformlar için kimlik doğrulamalı öneriler
                matched.forEach { entity ->
                    val subtitle = entity.username.ifBlank { entity.email }.ifBlank { "Kilidi aç ve doldur" }
                    val dataset = buildAuthenticatedDataset(
                        parsed = parsed,
                        platformId = entity.id,
                        title = entity.platformName,
                        subtitle = subtitle,
                        searchHint = token,
                        requestCode = requestCodeSeed++
                    )
                    responseBuilder.addDataset(dataset)
                }

                // Her zaman "Password Vault'tan Seç…" seçeneği ekle
                responseBuilder.addDataset(
                    buildAuthenticatedDataset(
                        parsed = parsed,
                        platformId = AutofillAuthActivity.PICK_FROM_VAULT_ID,
                        title = "Password Vault'tan Seç…",
                        subtitle = "Kimlik doğrula ve kayıt seç",
                        searchHint = token,
                        requestCode = requestCodeSeed++
                    )
                )

                // Şifre alanı varsa yeni kayıt kaydetme teklifini ekle
                val saveIds = listOfNotNull(parsed.usernameId, parsed.passwordId).toTypedArray()
                if (parsed.passwordId != null && saveIds.isNotEmpty()) {
                    val saveType = if (parsed.usernameId != null) {
                        SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD
                    } else {
                        SaveInfo.SAVE_DATA_TYPE_PASSWORD
                    }
                    responseBuilder.setSaveInfo(SaveInfo.Builder(saveType, saveIds).build())
                }

                callback.onSuccess(responseBuilder.build())
            } catch (e: Exception) {
                callback.onSuccess(null)
            }
        }

        cancellationSignal.setOnCancelListener { job.cancel() }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess()
            return
        }

        val parsed = AutofillFieldParser.parse(structure)
        if (parsed.passwordValue.isBlank()) {
            callback.onSuccess()
            return
        }

        serviceScope.launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    AutofillEntryPoint::class.java
                )
                val token = AutofillFieldParser.extractSearchToken(parsed.webDomain, parsed.packageName)
                val displayName = token.replaceFirstChar { it.uppercase() }.ifBlank { "Yeni Kayıt" }

                entryPoint.platformRepository().addPlatform(
                    platform = Platform(
                        platformName = displayName,
                        username = parsed.usernameValue,
                        website = parsed.webDomain.orEmpty(),
                        notes = "Android Otomatik Doldurma ile kaydedildi"
                    ),
                    initialPassword = parsed.passwordValue
                )
                callback.onSuccess()
            } catch (e: Exception) {
                callback.onFailure("Kayıt sırasında hata oluştu")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    @Suppress("DEPRECATION")
    private fun buildAuthenticatedDataset(
        parsed: ParsedAutofillFields,
        platformId: Long,
        title: String,
        subtitle: String,
        searchHint: String,
        requestCode: Int
    ): Dataset {
        val presentation = RemoteViews(packageName, R.layout.autofill_item).apply {
            setTextViewText(R.id.autofill_title, title)
            setTextViewText(R.id.autofill_subtitle, subtitle)
        }

        val authIntent = Intent(this, AutofillAuthActivity::class.java).apply {
            putExtra(AutofillAuthActivity.EXTRA_PLATFORM_ID, platformId)
            putExtra(AutofillAuthActivity.EXTRA_USERNAME_ID, parsed.usernameId)
            putExtra(AutofillAuthActivity.EXTRA_PASSWORD_ID, parsed.passwordId)
            putExtra(AutofillAuthActivity.EXTRA_SEARCH_HINT, searchHint)
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val intentSender = PendingIntent.getActivity(this, requestCode, authIntent, flags).intentSender

        val datasetBuilder = Dataset.Builder(presentation)
        parsed.usernameId?.let { id ->
            datasetBuilder.setValue(id, AutofillValue.forText(""))
        }
        parsed.passwordId?.let { id ->
            datasetBuilder.setValue(id, AutofillValue.forText(""))
        }
        datasetBuilder.setAuthentication(intentSender)
        return datasetBuilder.build()
    }
}

package app.dapter.finance.data.currency

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import app.dapter.finance.data.local.UserProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Service for fetching and caching currency exchange rates with 100% offline-first fallback.
 * Rates represent how many KZT 1 unit of the given currency is worth (e.g., USD = 495.0 KZT).
 */
class CurrencyRateService(
    context: Context,
    private val isAirGappedProvider: () -> Boolean = { UserProfileManager.isAirGapped(context) }
) {

    private val prefs: SharedPreferences = context.getSharedPreferences("currency_rates_cache", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "CurrencyRateService"
        private const val API_URL = "https://open.er-api.com/v6/latest/KZT"
        private const val KEY_LAST_UPDATED = "last_updated_timestamp"

        // Realistic baseline offline fallback rates (1 unit of currency in KZT)
        val DEFAULT_RATES = mapOf(
            "KZT" to 1.0,
            "USD" to 495.0,
            "EUR" to 535.0,
            "RUB" to 5.30,
            "CNY" to 68.5,
            "GBP" to 635.0,
            "TRY" to 13.5,
            "AED" to 134.8
        )

        @Volatile
        private var INSTANCE: CurrencyRateService? = null

        fun getInstance(context: Context): CurrencyRateService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CurrencyRateService(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val _rates = MutableStateFlow<Map<String, Double>>(loadCachedRates())
    val rates: StateFlow<Map<String, Double>> = _rates.asStateFlow()

    private val _lastUpdated = MutableStateFlow<Long>(prefs.getLong(KEY_LAST_UPDATED, 0L))
    val lastUpdated: StateFlow<Long> = _lastUpdated.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /**
     * Loads rates from persistent SharedPreferences cache, falling back to default values.
     */
    private fun loadCachedRates(): Map<String, Double> {
        val result = DEFAULT_RATES.toMutableMap()
        for (currency in DEFAULT_RATES.keys) {
            if (currency == "KZT") continue
            val cachedRate = prefs.getFloat("rate_$currency", 0f).toDouble()
            if (cachedRate > 0.0) {
                result[currency] = cachedRate
            }
        }
        return result
    }

    /**
     * Fetches fresh exchange rates from public API in a background coroutine.
     * Silently falls back to cached rates if offline or an error occurs.
     */
    suspend fun refreshRates(): Boolean = withContext(Dispatchers.IO) {
        if (isAirGappedProvider()) {
            Log.d(TAG, "Air-Gapped Mode enabled: skipping online currency rate refresh")
            return@withContext false
        }
        if (_isRefreshing.value) return@withContext false
        _isRefreshing.value = true
        var success = false

        try {
            val url = URL(API_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }

            if (connection.responseCode in 200..299) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val jsonStr = reader.use { it.readText() }
                val root = JSONObject(jsonStr)

                if (root.has("rates")) {
                    val ratesObj = root.getJSONObject("rates")
                    val updatedRates = _rates.value.toMutableMap()
                    val editor = prefs.edit()

                    // open.er-api.com returns rates where base is KZT: e.g. "USD": 0.00202
                    // We invert it so that 1 USD = 1 / 0.00202 = 495.0 KZT
                    for (curr in listOf("USD", "EUR", "RUB", "CNY", "GBP", "TRY", "AED")) {
                        if (ratesObj.has(curr)) {
                            val rateAgainstKzt = ratesObj.optDouble(curr, 0.0)
                            if (rateAgainstKzt > 0.0) {
                                val kztPerUnit = 1.0 / rateAgainstKzt
                                updatedRates[curr] = kztPerUnit
                                editor.putFloat("rate_$curr", kztPerUnit.toFloat())
                            }
                        }
                    }

                    val now = System.currentTimeMillis()
                    editor.putLong(KEY_LAST_UPDATED, now)
                    editor.apply()

                    _rates.value = updatedRates
                    _lastUpdated.value = now
                    success = true
                    Log.d(TAG, "Successfully refreshed currency rates: $updatedRates")
                }
            } else {
                Log.w(TAG, "Currency API responded with code: ${connection.responseCode}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to refresh currency rates (device offline or timeout): ${e.message}")
        } finally {
            _isRefreshing.value = false
        }
        success
    }

    /**
     * Converts an amount from a given currency to target currency (default: KZT).
     */
    fun convert(amount: Double, fromCurrency: String, toCurrency: String = "KZT"): Double {
        val fromUpper = fromCurrency.uppercase().trim()
        val toUpper = toCurrency.uppercase().trim()
        if (fromUpper == toUpper) return amount

        val currentRates = _rates.value
        val fromInKzt = currentRates[fromUpper] ?: DEFAULT_RATES[fromUpper] ?: 1.0
        val toInKzt = currentRates[toUpper] ?: DEFAULT_RATES[toUpper] ?: 1.0

        if (toInKzt <= 0.0) return amount
        // Convert to KZT first, then to target currency
        val amountInKzt = amount * fromInKzt
        return amountInKzt / toInKzt
    }

    /**
     * Returns the exchange rate of 1 unit of foreign currency in KZT.
     */
    fun getRateToKzt(currency: String): Double {
        val curr = currency.uppercase().trim()
        return _rates.value[curr] ?: DEFAULT_RATES[curr] ?: 1.0
    }
}

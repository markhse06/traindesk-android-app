package com.example.traindesk.data.repository

import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.ReportSummaryResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReportRepository(
    private val apiService: ApiService
) {
    suspend fun getSummary(startedAt: String? = null, endedAt: String? = null): Result<ReportSummaryResponse> =
        withContext(Dispatchers.IO) {
            return@withContext try {
                val response = apiService.getReportSummary(startedAt, endedAt)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("Server returned ${response.code()} while loading report"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

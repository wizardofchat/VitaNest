package com.vitanest.app.data.repository

// © 2026 Sumeet Garg — VitaNest
// VitaClawRepository — all API calls, single source of truth
// Updated: getDcaDetail + getPortfolioOrders added;
//          getTodayObservations + postObservationFeedback added;
//          getGrowth added for /growth endpoint;
//          getWhoopAnalytics + getWhoopSynthesis added for health analytics;
//          getWhoopAnalytics now passes patterns=true via Retrofit default;
//          getPaperTrade/runPaperTrade replaced by getBuddieTrades,
//          getBuddieBudget, getBuddieCandidates for new Trade tab;
//          getBankingSummary + getBankingTransactions added for Banking tab ☘️

import com.vitanest.app.data.remote.AskRequest
import com.vitanest.app.data.remote.AskResponse
import com.vitanest.app.data.remote.BriefResponse
import com.vitanest.app.data.remote.BuddieBudgetResponse
import com.vitanest.app.data.remote.BuddieCandidatesResponse
import com.vitanest.app.data.remote.BuddieGrowthCandidatesResponse
import com.vitanest.app.data.remote.BuddieQueryRequest
import com.vitanest.app.data.remote.BuddieQueryResponse
import com.vitanest.app.data.remote.AskApproveRequest
import com.vitanest.app.data.remote.AskApproveResponse
import com.vitanest.app.data.remote.AskHistoryResponse
import com.vitanest.app.data.remote.ModellingPickRequest
import com.vitanest.app.data.remote.ModellingPickResponse
import com.vitanest.app.data.remote.ModellingRequest
import com.vitanest.app.data.remote.ModellingResponse
import com.vitanest.app.data.remote.TradeFeedbackResponse
import com.vitanest.app.data.remote.BuddieTradesResponse
import com.vitanest.app.data.remote.ChatHistoryResponse
import com.vitanest.app.data.remote.ChatOpeningResponse
import com.vitanest.app.data.remote.ChatRequest
import com.vitanest.app.data.remote.ChatResponse
import com.vitanest.app.data.remote.DcaDetailResponse
import com.vitanest.app.data.remote.DividendDataResponse
import com.vitanest.app.data.remote.EnergyResponse
import com.vitanest.app.data.remote.FeedbackRequest
import com.vitanest.app.data.remote.FinanceAnalyticsResponse
import com.vitanest.app.data.remote.FinanceSynthesisResponse
import com.vitanest.app.data.remote.GoalsResponse
import com.vitanest.app.data.remote.GrowthResponse
import com.vitanest.app.data.remote.HealthResponse
import com.vitanest.app.data.remote.IncomeStressRequest
import com.vitanest.app.data.remote.IncomeStressResponse
import com.vitanest.app.data.remote.IntentsResponse
import com.vitanest.app.data.remote.ObservationsResponse
import com.vitanest.app.data.remote.DownloadedReportFile
import com.vitanest.app.data.remote.OfflineHealthReportRequest
import com.vitanest.app.data.remote.OfflineReportRequest
import com.vitanest.app.data.remote.OrderLevelReportRequest
import com.vitanest.app.data.remote.TickerReportRequest
import com.vitanest.app.data.remote.OfflineReportSubmitResponse
import com.vitanest.app.data.remote.OrdersSummaryResponse
import com.vitanest.app.data.remote.PendingOfflineResponse
import com.vitanest.app.data.remote.PiesResponse
import com.vitanest.app.data.remote.PortfolioResponse
import com.vitanest.app.data.remote.QuotaResponse
import com.vitanest.app.data.remote.RetrofitClient
import com.vitanest.app.data.remote.WhoopResponse
import com.vitanest.app.data.remote.WhoopSynthesisResponse
import com.vitanest.app.data.remote.BankingAllMonthsResponse
import com.vitanest.app.data.remote.BankingSummaryResponse
import com.vitanest.app.data.remote.BankingTransactionsResponse

open class VitaClawRepository {

    protected val apiService = RetrofitClient.apiService

    // ── System ────────────────────────────────────────────────

    open suspend fun getHealth(): Result<HealthResponse> {
        return try {
            val r = apiService.getHealth()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /health"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getQuota(): Result<QuotaResponse> {
        return try {
            val r = apiService.getQuota()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /quota"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Ask (legacy) ──────────────────────────────────────────

    open suspend fun askQuestion(query: String, context: String? = null): Result<AskResponse> {
        return try {
            val r = apiService.askQuestion(AskRequest(query = query, context = context))
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /ask"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Chat ──────────────────────────────────────────────────

    open suspend fun sendChat(
        message: String,
        offline: Boolean = false
    ): Result<ChatResponse> {
        return try {
            val r = apiService.sendChat(ChatRequest(message = message, offline = offline))
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat"))
            } else if (r.code() == 429) {
                Result.failure(Exception("Daily chat limit reached (50/day). Resets at midnight."))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun postBuddieQuery(question: String): Result<BuddieQueryResponse> {
        return try {
            val r = apiService.postBuddieQuery(BuddieQueryRequest(question = question))
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /buddie/query"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Ask screen ────────────────────────────────────────────

    // ASK_RESULT_RECOVERY_V1: if the connection drops, fetch the reply the server saved.
    open suspend fun askBuddie(question: String, previousId: Int?, fresh: Boolean = false): Result<BuddieQueryResponse> {
        val requestId = java.util.UUID.randomUUID().toString()
        return try {
            val r = apiService.postBuddieQuery(
                BuddieQueryRequest(question = question, previousId = previousId, fresh = fresh, requestId = requestId)
            )
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: java.net.ConnectException) {
            Result.failure(e) // never reached the server
        } catch (e: java.net.UnknownHostException) {
            Result.failure(e)
        } catch (e: java.io.IOException) {
            val saved = recoverAskResult(requestId)
            if (saved != null) Result.success(saved) else Result.failure(e)
        } catch (e: Exception) { Result.failure(e) }
    }

    private suspend fun recoverAskResult(requestId: String): BuddieQueryResponse? {
        repeat(18) {
            kotlinx.coroutines.delay(5_000L)
            try {
                val r = apiService.getAskResult(requestId)
                val body = r.body()
                if (r.isSuccessful && body != null) return body
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // still unreachable: try again
            }
        }
        return null
    }

    open suspend fun approveAsk(id: Int, approved: Boolean): Result<AskApproveResponse> {
        return try {
            val r = apiService.approveAsk(id, AskApproveRequest(approved))
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getAskHistory(): Result<AskHistoryResponse> {
        return try {
            val r = apiService.getAskHistory()
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Modelling ─────────────────────────────────────────────

    open suspend fun getModelling(request: ModellingRequest): Result<ModellingResponse> {
        return try {
            val r = apiService.postModelling(request)
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun pickModelling(option: String, sessionId: Int): Result<ModellingPickResponse> {
        return try {
            val r = apiService.pickModelling(ModellingPickRequest(option, sessionId))
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getChatOpening(): Result<ChatOpeningResponse> {
        return try {
            val r = apiService.getChatOpening()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/opening"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getChatHistory(): Result<ChatHistoryResponse> {
        return try {
            val r = apiService.getChatHistory()
            if (r.isSuccessful) {
                val list = r.body() ?: emptyList()
                Result.success(ChatHistoryResponse(exchanges = list))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getChatOfflinePending(): Result<PendingOfflineResponse> {
        return try {
            val r = apiService.getChatOfflinePending()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/offline/pending"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun ackOfflineMessage(jobId: String): Result<Unit> {
        return try {
            val r = apiService.ackOfflineMessage(jobId)
            if (r.isSuccessful) Result.success(Unit)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Reports ───────────────────────────────────────────────
    // order_pnl_report is the first report type. Submission flows through
    // the same job_id/poll lifecycle as Dolphin chat jobs — see
    // getChatOfflinePending() above, which returns both job kinds in one
    // list. tickers must be non-empty — no "--all", confirmed deliberate
    // server-side (order_pnl_report VitaNest Integration Contract).

    open suspend fun submitOfflineReport(
        tickers: List<String>,
        dateFrom: String? = null,
        dateTo: String? = null,
        top5: Boolean = false,
        rankBy: String = "dca"
    ): Result<OfflineReportSubmitResponse> {
        return try {
            val r = apiService.submitOfflineReport(
                OfflineReportRequest(
                    tickers  = tickers,
                    dateFrom = dateFrom,
                    dateTo   = dateTo,
                    top5     = top5,
                    rankBy   = rankBy
                )
            )
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/offline/report"))
            } else {
                val errorDetail = r.errorBody()?.string() ?: "no error body"
                Result.failure(Exception("HTTP ${r.code()}: $errorDetail"))
            }
        } catch (e: Exception) { Result.failure(e) }
    }

    // whoop_health_report — second report type, disjoint param shape from
    // order_pnl_report (no tickers; date range + detail dates + formats).
    // formats is sent through, but VitaNest only ever surfaces the single
    // "preferred" file from the response — see OfflineHealthReportRequest
    // doc comment for why.
    open suspend fun submitOfflineHealthReport(
        dateFrom: String? = null,
        dateTo: String? = null,
        detailDates: List<String>? = null,
        formats: List<String> = listOf("xlsx", "pdf")
    ): Result<OfflineReportSubmitResponse> {
        return try {
            val r = apiService.submitOfflineHealthReport(
                OfflineHealthReportRequest(
                    dateFrom    = dateFrom,
                    dateTo      = dateTo,
                    detailDates = detailDates,
                    formats     = formats
                )
            )
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/offline/health-report"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // Ticker Full Picture — every current holding, no filtering. ~9-10s.
    open suspend fun submitTickerReport(): Result<OfflineReportSubmitResponse> {
        return try {
            val r = apiService.submitTickerReport(TickerReportRequest())
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/offline/ticker-report"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // Order-Level — every order ever placed, full history, no filtering.
    // ~12s. Known limitation: USD/UCITS dual-listed tickers (ARKK, ARKG,
    // ARKI, NDIA confirmed) may show implausible PnL% — backend pricing
    // bug, not fixable here.
    open suspend fun submitOrderLevelReport(): Result<OfflineReportSubmitResponse> {
        return try {
            val r = apiService.submitOrderLevelReport(OrderLevelReportRequest())
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /chat/offline/order-level-report"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // Returns raw file bytes + the server's actual Content-Type header —
    // callers must not guess format from job type (that was the bug:
    // isHealthReportJob()-style heuristics silently mislabel any newer
    // report type, producing a file WhatsApp/etc. reject as invalid).
    // Caller (UI layer) must confirm PendingOfflineItem.hasFile is true
    // before calling this — a 404 here means the job has no associated
    // file or it no longer exists on disk.
    open suspend fun downloadOfflineJobFile(jobId: String): Result<DownloadedReportFile> {
        return try {
            val r = apiService.downloadOfflineJobFile(jobId)
            if (r.isSuccessful) {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { r.body()?.bytes() }
                if (bytes != null) {
                    val contentType = r.headers()["Content-Type"] ?: "application/octet-stream"
                    Result.success(DownloadedReportFile(bytes, contentType))
                }
                else Result.failure(Exception("Empty file response for job $jobId"))
            } else if (r.code() == 404) {
                Result.failure(Exception("Report file not found — job may have no file or it was removed"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Money report ──────────────────────────────────────────

    open suspend fun getMoneyReportMonths(): Result<List<String>> {
        return try {
            val r = apiService.getMoneyReportMonths()
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body.months)
            else Result.failure(Exception(moneyReportError(r.code())))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun downloadMoneyReport(month: String): Result<ByteArray> {
        return try {
            val r = apiService.downloadMoneyReport(month)
            if (r.isSuccessful) {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    r.body()?.bytes()
                }
                if (bytes != null && bytes.isNotEmpty()) Result.success(bytes)
                else Result.failure(Exception("Empty report file"))
            } else Result.failure(Exception(moneyReportError(r.code())))
        } catch (e: Exception) { Result.failure(e) }
    }

    private fun moneyReportError(code: Int): String = when (code) {
        401 -> "API key rejected"
        404 -> "No report for that month"
        else -> "HTTP $code"
    }

    // ── Intents ───────────────────────────────────────────────

    open suspend fun getIntents(): Result<IntentsResponse> {
        return try {
            val r = apiService.getIntents()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /intents"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Portfolio ─────────────────────────────────────────────

    open suspend fun getPortfolio(): Result<PortfolioResponse> {
        return try {
            val r = apiService.getPortfolio()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getPortfolioPies(): Result<PiesResponse> {
        return try {
            val r = apiService.getPortfolioPies()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /portfolio/pies"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getDividendData(): Result<DividendDataResponse> {
        return try {
            val r = apiService.getDividendData()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /portfolio/dividend-data"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getDcaDetail(ticker: String): Result<DcaDetailResponse> {
        return try {
            val r = apiService.getDcaDetail(ticker)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /portfolio/dca/$ticker"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getPortfolioOrders(
        tickers: String = "ALL",
        days: Int = 90,
        limit: Int = 50
    ): Result<OrdersSummaryResponse> {
        return try {
            val r = apiService.getPortfolioOrders(tickers, days, limit)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /portfolio/orders"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun runIncomeStress(
        request: IncomeStressRequest = IncomeStressRequest()
    ): Result<IncomeStressResponse> {
        return try {
            val r = apiService.runIncomeStress(request)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /portfolio/income-stress"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Brief ─────────────────────────────────────────────────

    open suspend fun getBrief(): Result<BriefResponse> {
        return try {
            val r = apiService.getBrief()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /brief"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Whoop ─────────────────────────────────────────────────

    open suspend fun getWhoop(date: String? = null): Result<WhoopResponse> {
        return try {
            val r = apiService.getWhoop(date)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /whoop"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getWhoopAnalytics(range: String): Result<WhoopResponse> {
        return try {
            val r = apiService.getWhoopAnalytics(range)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /whoop?range=$range&patterns=true"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getWhoopSynthesis(range: String): Result<WhoopSynthesisResponse> {
        return try {
            val r = apiService.getWhoopSynthesis(range)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /whoop/synthesis?range=$range"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Goals ─────────────────────────────────────────────────

    open suspend fun getGoals(): Result<GoalsResponse> {
        return try {
            val r = apiService.getGoals()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /goals"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Energy ────────────────────────────────────────────────

    open suspend fun getEnergy(): Result<EnergyResponse> {
        return try {
            val r = apiService.getEnergy()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /energy"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Buddie Observations ───────────────────────────────────

    open suspend fun getTodayObservations(obsDate: String? = null): Result<ObservationsResponse> {
        return try {
            val r = apiService.getTodayObservations(obsDate = obsDate)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /buddie/observations/today"))
            } else if (r.code() == 404) {
                Result.success(ObservationsResponse(date = "", count = 0, observations = emptyList()))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getUnratedObservations(): Result<ObservationsResponse> {
        return try {
            val r = apiService.getUnratedObservations()
            val body = r.body()
            if (r.isSuccessful && body != null) Result.success(body)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun postObservationFeedback(id: Int, rating: String): Result<Unit> {
        return try {
            val r = apiService.postObservationFeedback(id, FeedbackRequest(rating = rating))
            if (r.isSuccessful) Result.success(Unit)
            else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Growth ───────────────────────────────────────────────

    open suspend fun getGrowth(
        days: Int? = 30,
        fromDate: String? = null,
        toDate: String? = null
    ): Result<GrowthResponse> {
        return try {
            val effectiveDays = if (fromDate != null) null else days
            val r = apiService.getGrowth(
                days     = effectiveDays,
                fromDate = fromDate,
                toDate   = toDate
            )
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /growth"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Finance Analytics ─────────────────────────────────────

    open suspend fun getFinanceAnalytics(range: String): Result<FinanceAnalyticsResponse> {
        return try {
            val r = apiService.getFinanceAnalytics(range)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /finance/analytics?range=$range"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getFinanceSynthesis(range: String): Result<FinanceSynthesisResponse> {
        return try {
            val r = apiService.getFinanceSynthesis(range)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /finance/synthesis?range=$range"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Buddie Trade ─────────────────────────────────────────
    // Replaces getPaperTrade / runPaperTrade — three focused endpoints

    open suspend fun getBuddieTrades(
        month: String? = null,
        status: String? = null
    ): Result<BuddieTradesResponse> {
        return try {
            val r = apiService.getBuddieTrades(month = month, status = status)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /buddie/trades"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getBuddieBudget(months: Int = 3): Result<BuddieBudgetResponse> {
        return try {
            val r = apiService.getBuddieBudget(months = months)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /buddie/budget"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getBuddieCandidates(): Result<BuddieCandidatesResponse> {
        return try {
            val r = apiService.getBuddieCandidates(track = "income")
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /buddie/candidates?track=income"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    // Returns null result gracefully when growth report not yet generated (pre-09:00 first run)
    open suspend fun getBuddieGrowthCandidates(): Result<BuddieGrowthCandidatesResponse> {
        return try {
            val r = apiService.getBuddieGrowthCandidates(track = "growth")
            when (r.code()) {
                200  -> {
                    val body = r.body()
                    if (body != null) Result.success(body)
                    else Result.failure(Exception("Empty response from /buddie/candidates?track=growth"))
                }
                404  -> Result.failure(Exception("not_yet_generated"))
                else -> Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
            }
        } catch (e: Exception) { Result.failure(e) }
    }

    // action = "executed" | "skipped"
    // 200 → Result.success(TradeFeedbackResponse)
    // 403 → Result.failure("window_closed")
    // 409 → Result.failure("already_recorded")
    open suspend fun postTradeFeedback(
        id:     Int,
        action: String
    ): Result<TradeFeedbackResponse> {
        return try {
            val r = apiService.postTradeFeedback(id = id, action = action)
            when (r.code()) {
                200  -> {
                    val body = r.body()
                    if (body != null) Result.success(body)
                    else Result.failure(Exception("Empty response from /buddie/trades/$id/feedback"))
                }
                403  -> Result.failure(Exception("window_closed"))
                409  -> Result.failure(Exception("already_recorded"))
                else -> Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
            }
        } catch (e: Exception) { Result.failure(e) }
    }

    // ── Banking ───────────────────────────────────────────────
    // month=null  → current month (full summary with trend + net_worth)
    // month=YYYY-MM → single month flat response
    // month=all   → all months map

    open suspend fun getBankingSummary(
        month: String? = null
    ): Result<BankingSummaryResponse> {
        return try {
            val r = apiService.getBankingSummary(month = month)
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /banking/summary"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getBankingAllMonths(): Result<BankingAllMonthsResponse> {
        return try {
            val r = apiService.getBankingAllMonths()
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /banking/summary?month=all"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }

    open suspend fun getBankingTransactions(
        month:    String? = null,
        category: String? = null,
        view:     String? = null,
        sort:     String? = null
    ): Result<BankingTransactionsResponse> {
        return try {
            val r = apiService.getBankingTransactions(
                month    = month,
                category = category,
                view     = view,
                sort     = sort
            )
            if (r.isSuccessful) {
                val body = r.body()
                if (body != null) Result.success(body)
                else Result.failure(Exception("Empty response from /banking/transactions"))
            } else Result.failure(Exception("HTTP ${r.code()}: ${r.message()}"))
        } catch (e: Exception) { Result.failure(e) }
    }
}
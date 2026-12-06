package com.algions.schoolmanagement.network

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val message: String, val isAuthExpired: Boolean = false) : NetworkResult<Nothing>()
}

/**
 * Executes a Retrofit call and maps HTTP/network failures into user-actionable
 * messages while always rethrowing [CancellationException] for structured concurrency.
 */
suspend fun <T> safeApiCall(block: suspend () -> Response<T>): NetworkResult<T> {
    return try {
        val response = block()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                NetworkResult.Success(body)
            } else {
                NetworkResult.Error("The server returned an empty response. Please try again.")
            }
        } else {
            val code = response.code()
            val fallback = when (code) {
                401 -> "Your session expired. Sign in again to continue."
                403 -> "You don't have access to perform this action."
                404 -> "The requested school record was not found."
                502, 503, 504 -> "The school server is starting up or temporarily unavailable. Wait a moment and retry."
                else -> "Request failed (code $code). Please try again."
            }
            val message = response.errorBody().toApiErrorMessage(fallback)
            NetworkResult.Error(
                message = message,
                isAuthExpired = code == 401,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SocketTimeoutException) {
        NetworkResult.Error("The school server took too long to respond. Please try again.")
    } catch (_: UnknownHostException) {
        NetworkResult.Error("Cannot reach the school server. Check your internet connection and retry.")
    } catch (_: IOException) {
        NetworkResult.Error("Network connection interrupted. Check your internet and try again.")
    } catch (_: Exception) {
        NetworkResult.Error("Something unexpected happened. Please try again.")
    }
}

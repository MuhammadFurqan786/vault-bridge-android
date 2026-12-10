package dev.furqan.vaultbridge.core

/**
 * Outcome of any operation that can fail. Repositories return this instead of throwing,
 * so callers have to handle the failure branch and no exception crosses a layer boundary.
 */
sealed interface Result<out T> {
    data class Ok<out T>(val value: T) : Result<T>

    data class Err(val failure: Failure) : Result<Nothing>
}

sealed interface Failure {
    /** A secret with this label is not in the vault. */
    data object NotFound : Failure

    /** Stored bytes could not be decrypted: wrong key, key invalidated, or tampered data. */
    data object Corrupted : Failure

    data class Storage(val reason: String) : Failure

    data class InvalidInput(val reason: String) : Failure

    /** A web page sent a message the bridge does not understand. */
    data class InvalidRequest(val reason: String) : Failure

    /** A web page from an origin the user has not allowed tried to use the bridge. */
    data class OriginNotAllowed(val origin: String) : Failure

    data object UserRejected : Failure

    /** No installed browser can show a Custom Tab, and no browser at all can open the link. */
    data object NoBrowser : Failure

    /** The callback came back with a state value that does not match the session we started. */
    data object StateMismatch : Failure

    data class Billing(val code: Int, val reason: String) : Failure
}

inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
    is Result.Ok -> Result.Ok(transform(value))
    is Result.Err -> this
}

inline fun <T, R> Result<T>.flatMap(transform: (T) -> Result<R>): Result<R> = when (this) {
    is Result.Ok -> transform(value)
    is Result.Err -> this
}

fun Failure.message(): String = when (this) {
    Failure.NotFound -> "No secret with that label"
    Failure.Corrupted -> "Stored secret could not be decrypted"
    is Failure.Storage -> "Storage error: $reason"
    is Failure.InvalidInput -> reason
    is Failure.InvalidRequest -> "Bad request: $reason"
    is Failure.OriginNotAllowed -> "Origin not allowed: $origin"
    Failure.UserRejected -> "Rejected by the user"
    Failure.NoBrowser -> "No browser available"
    Failure.StateMismatch -> "Callback state did not match"
    is Failure.Billing -> "Billing error $code: $reason"
}

/** Stable machine-readable code sent back to web pages over the bridge. */
fun Failure.code(): String = when (this) {
    Failure.NotFound -> "not_found"
    Failure.Corrupted -> "corrupted"
    is Failure.Storage -> "storage"
    is Failure.InvalidInput -> "invalid_input"
    is Failure.InvalidRequest -> "invalid_request"
    is Failure.OriginNotAllowed -> "origin_not_allowed"
    Failure.UserRejected -> "user_rejected"
    Failure.NoBrowser -> "no_browser"
    Failure.StateMismatch -> "state_mismatch"
    is Failure.Billing -> "billing"
}

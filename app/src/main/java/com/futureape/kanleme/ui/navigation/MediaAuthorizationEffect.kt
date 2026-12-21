package com.futureape.kanleme.ui.navigation

import android.app.Activity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import com.futureape.kanleme.ui.viewmodel.PendingMediaAuthorization
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.yield

@Composable
internal fun MediaAuthorizationEffect(viewModel: KanlemeViewModel, pending: PendingMediaAuthorization?) {
    if (pending == null) return
    val owner = LocalActivityResultRegistryOwner.current ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val operationId = pending.operationId
    var launcher by remember(operationId, owner) {
        mutableStateOf<ActivityResultLauncher<IntentSenderRequest>?>(null)
    }
    DisposableEffect(operationId, owner) {
        val registered = owner.activityResultRegistry.register(
            "media-authorization:$operationId",
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            viewModel.onMediaAuthorizationResult(operationId, result.resultCode == Activity.RESULT_OK)
        }
        launcher = registered
        onDispose {
            launcher = null
            registered.unregister()
        }
    }
    val activeLauncher = launcher ?: return
    LaunchedEffect(operationId, pending.request, lifecycle, activeLauncher) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val request = pending.request
            if (request == null) {
                // Register the operation key first so a result restored by Android takes priority.
                yield()
                viewModel.reconcileMediaAuthorization(operationId)
            } else {
                try {
                    viewModel.launchMediaAuthorization(
                        operationId,
                        isReady = { launcher === activeLauncher && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) },
                    ) {
                        activeLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    viewModel.onMediaAuthorizationLaunchFailed(operationId)
                }
            }
        }
    }
}

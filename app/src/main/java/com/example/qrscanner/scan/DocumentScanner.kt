package com.example.qrscanner.scan

import com.example.qrscanner.R
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/**
 * Google's ML Kit document scanner: camera, automatic page-edge detection, crop and clean-up,
 * all on the device. Runs through Google Play services, so the app needs no camera code for it.
 *
 * Returns a function that opens the scanner; [onScanned] receives the page images.
 */
@Composable
fun rememberDocumentScanner(pageLimit: Int, onScanned: (List<Uri>) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onScanned)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val result = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
            callback(result?.pages?.map { it.imageUri }.orEmpty())
        }
    }
    return {
        val activity = context.findActivity()
        if (activity != null) {
            scannerClient(pageLimit).getStartScanIntent(activity)
                .addOnSuccessListener { sender -> launcher.launch(IntentSenderRequest.Builder(sender).build()) }
                .addOnFailureListener {
                    Toast.makeText(
                        context,
                        context.getString(R.string.msg_scanner_needs_gms),
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }
}

private fun scannerClient(pageLimit: Int): GmsDocumentScanner = GmsDocumentScanning.getClient(
    GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setPageLimit(pageLimit)
        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()
)

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

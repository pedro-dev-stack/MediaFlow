package com.mediaflow.core.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * A partir do Android 10 (API 29) o app grava em `MediaStore` e **não precisa de
 * nenhuma permissão de armazenamento** para publicar os próprios arquivos.
 * Só o caminho legado (API <= 28) exige `WRITE_EXTERNAL_STORAGE`.
 *
 * Antes esta classe pedia `READ_MEDIA_IMAGES/VIDEO/AUDIO` no primeiro frame do app,
 * o que é desnecessário e hostil (o usuário levava dois diálogos antes de usar nada).
 */
object StoragePermission {

    private const val REQUEST_CODE = 1002

    fun isGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun request(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        val granted = ContextCompat.checkSelfPermission(activity, permission) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(activity, arrayOf(permission), REQUEST_CODE)
        }
    }

    fun onRequestPermissionsResult(requestCode: Int, grantResults: IntArray): Boolean {
        if (requestCode == REQUEST_CODE) {
            return grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        }
        return false
    }
}

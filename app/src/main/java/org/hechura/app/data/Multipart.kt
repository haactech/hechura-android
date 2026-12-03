package org.hechura.app.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

const val IMAGE_FIELD = "image"
const val IMAGE_FILE_NAME = "outfit.jpg"
const val IMAGE_MIME = "image/jpeg"

/** JPEG part for `POST /session/{id}/image`. */
fun imagePart(jpeg: ByteArray): MultipartBody.Part =
    MultipartBody.Part.createFormData(
        IMAGE_FIELD,
        IMAGE_FILE_NAME,
        jpeg.toRequestBody(IMAGE_MIME.toMediaType()),
    )

/**
 * The multipart body the iOS client builds by hand. OkHttp produces an
 * equivalent part; this helper exists so the contract (field, filename,
 * mime, framing) stays testable without a device.
 */
fun buildMultipartBody(
    boundary: String,
    fieldName: String,
    fileName: String,
    mimeType: String,
    data: ByteArray,
): ByteArray {
    val head = buildString {
        append("--").append(boundary).append("\r\n")
        append("Content-Disposition: form-data; name=\"")
        append(fieldName)
        append("\"; filename=\"")
        append(fileName)
        append("\"\r\n")
        append("Content-Type: ").append(mimeType).append("\r\n\r\n")
    }.toByteArray(Charsets.UTF_8)
    val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
    return head + data + tail
}

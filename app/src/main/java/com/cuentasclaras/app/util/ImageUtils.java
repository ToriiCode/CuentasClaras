package com.cuentasclaras.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Utilidad multimedia para gestionar la foto de perfil:
 * - Crea URIs seguras con FileProvider para la cámara.
 * - Decodifica imágenes evitando OutOfMemoryError.
 * - Recorta en círculo y guarda en el almacenamiento interno privado de la app.
 */
public final class ImageUtils {

    private static final int AVATAR_SIZE_PX = 384;

    private ImageUtils() {
    }

    /**
     * Crea un archivo temporal en caché y retorna su URI segura vía FileProvider para la cámara.
     */
    public static Uri createCameraImageUri(@NonNull Context context) throws IOException {
        File cameraDir = new File(context.getCacheDir(), "camera");
        if (!cameraDir.exists() && !cameraDir.mkdirs()) {
            throw new IOException("No se pudo crear el directorio temporal de cámara.");
        }
        File tempImage = File.createTempFile("capture_", ".jpg", cameraDir);
        String authority = context.getPackageName() + ".fileprovider";
        return FileProvider.getUriForFile(context, authority, tempImage);
    }

    /**
     * Lee una imagen desde Uri (cámara o galería), la recorta en círculo y la guarda como PNG
     * en el almacenamiento interno privado de la app.
     *
     * @return ruta absoluta del archivo interno guardado
     */
    public static String saveCircularAvatarFromUri(@NonNull Context context,
                                                   @NonNull Uri sourceUri,
                                                   @NonNull String userId) throws IOException {
        Bitmap decoded = decodeSampledBitmap(context, sourceUri, AVATAR_SIZE_PX, AVATAR_SIZE_PX);
        if (decoded == null) {
            throw new IOException("No se pudo leer la imagen seleccionada.");
        }

        Bitmap circular = cropToCircle(decoded, AVATAR_SIZE_PX);
        if (circular != decoded) {
            decoded.recycle();
        }

        File profileDir = new File(context.getFilesDir(), "profile");
        if (!profileDir.exists() && !profileDir.mkdirs()) {
            circular.recycle();
            throw new IOException("No se pudo crear la carpeta interna de perfil.");
        }

        String safeUid = userId.replaceAll("[^A-Za-z0-9_-]", "_");
        File outputFile = new File(profileDir, "avatar_" + safeUid + ".png");

        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            circular.compress(Bitmap.CompressFormat.PNG, 95, fos);
            fos.flush();
        } finally {
            circular.recycle();
        }

        return outputFile.getAbsolutePath();
    }

    /**
     * Carga el bitmap de la foto de perfil guardada en almacenamiento interno si existe.
     */
    @Nullable
    public static Bitmap loadProfileBitmap(@Nullable String filePath) {
        if (!InputValidator.isNotBlank(filePath)) {
            return null;
        }
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                return null;
            }
            return BitmapFactory.decodeFile(file.getAbsolutePath());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Elimina el archivo de foto de perfil almacenado internamente.
     */
    public static boolean deleteProfilePhoto(@Nullable String filePath) {
        if (!InputValidator.isNotBlank(filePath)) {
            return false;
        }
        try {
            File file = new File(filePath);
            return file.exists() && file.delete();
        } catch (Exception e) {
            return false;
        }
    }

    @Nullable
    private static Bitmap decodeSampledBitmap(Context context, Uri uri, int reqWidth, int reqHeight)
            throws IOException {
        BitmapFactory.Options boundsOptions = new BitmapFactory.Options();
        boundsOptions.inJustDecodeBounds = true;
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                return null;
            }
            BitmapFactory.decodeStream(is, null, boundsOptions);
        }

        BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
        decodeOptions.inSampleSize = calculateInSampleSize(boundsOptions, reqWidth, reqHeight);
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                return null;
            }
            return BitmapFactory.decodeStream(is, null, decodeOptions);
        }
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        int height = options.outHeight;
        int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            int halfHeight = height / 2;
            int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    /**
     * Recorta al centro en cuadrado, escala al tamaño objetivo y aplica máscara circular transparente.
     */
    private static Bitmap cropToCircle(Bitmap source, int targetSize) {
        int size = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - size) / 2;
        int y = (source.getHeight() - size) / 2;

        Bitmap squared = Bitmap.createBitmap(source, x, y, size, size);
        Bitmap scaled = Bitmap.createScaledBitmap(squared, targetSize, targetSize, true);
        if (squared != source && squared != scaled) {
            squared.recycle();
        }

        Bitmap output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));

        float radius = targetSize / 2f;
        canvas.drawCircle(radius, radius, radius, paint);
        scaled.recycle();
        return output;
    }
}

package kr.ntmore.cardtest;

import android.app.Activity;
import android.content.DialogInterface;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Build;
import android.os.CancellationSignal;

import java.util.concurrent.Executor;

public final class FingerLogin {
    public interface Callback {
        void onSuccess();

        void onError(String message);
    }

    private FingerLogin() {
    }

    public static boolean available(Activity activity) {
        if (Build.VERSION.SDK_INT >= 23) {
            FingerprintManager fingerprints = activity.getSystemService(FingerprintManager.class);
            return fingerprints != null
                    && fingerprints.isHardwareDetected()
                    && fingerprints.hasEnrolledFingerprints();
        }
        return false;
    }

    public static CancellationSignal start(Activity activity, final Callback callback) {
        if (!available(activity)) {
            callback.onError("등록된 지문이 없습니다.");
            return null;
        }
        final CancellationSignal cancel = new CancellationSignal();
        if (Build.VERSION.SDK_INT >= 28) {
            Executor executor = activity.getMainExecutor();
            BiometricPrompt prompt = new BiometricPrompt.Builder(activity)
                    .setTitle("지문으로 로그인")
                    .setDescription("등록된 지문으로 마지막 계정에 들어갑니다.")
                    .setNegativeButton("취소", executor, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            cancel.cancel();
                        }
                    })
                    .build();
            prompt.authenticate(cancel, executor, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    callback.onSuccess();
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED) {
                        return;
                    }
                    callback.onError(errString == null ? "지문 인식에 실패했습니다." : errString.toString());
                }
            });
            return cancel;
        }
        FingerprintManager fingerprints = activity.getSystemService(FingerprintManager.class);
        fingerprints.authenticate(null, cancel, 0, new FingerprintManager.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                callback.onSuccess();
            }

            @Override
            public void onAuthenticationError(int errorCode, CharSequence errString) {
                callback.onError(errString == null ? "지문 인식에 실패했습니다." : errString.toString());
            }
        }, null);
        return cancel;
    }
}

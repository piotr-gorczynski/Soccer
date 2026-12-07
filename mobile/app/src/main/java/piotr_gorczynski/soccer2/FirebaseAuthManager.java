package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import androidx.appcompat.app.AlertDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.OAuthProvider;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FacebookAuthProvider;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

import android.content.SharedPreferences;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.json.JSONObject;

public class FirebaseAuthManager {

    private final FirebaseAuth firebaseAuth;
    private final Context context;
    private AnalyticsManager analyticsManager;

    public FirebaseAuthManager(Context context) {
        this.context = context;
        this.firebaseAuth = FirebaseAuth.getInstance();
        
        // Get analytics manager from SoccerApp
        if (context.getApplicationContext() instanceof SoccerApp) {
            this.analyticsManager = ((SoccerApp) context.getApplicationContext()).getAnalyticsManager();
        }
    }

    private void reportAuthFailure(String method, String step, Exception error) {
        if (analyticsManager != null) analyticsManager.trackAuthFailure(method, step, error);
    }

    private void notifyLoginFailure(LoginCallback callback, String message,
                                    String method, String step, Exception error) {
        reportAuthFailure(method, step, error);
        callback.onLoginFailure(message);
    }

    private void notifyLoginSuccess(LoginCallback callback, String method) {
        PendingLoginSuccess.begin(context, firebaseAuth.getUid(), method);
        callback.onLoginSuccess();
    }

    /** Called only after a successful server profile read, before any profile writes. */
    boolean rejectDeletedProfile(com.google.firebase.firestore.DocumentSnapshot profile, String uid,
                                 String method, LoginCallback callback) {
        // A late response from an earlier login must not affect a newer session.
        FirebaseUser current = firebaseAuth.getCurrentUser();
        if (current == null || !uid.equals(current.getUid())) {
            callback.onLoginFailure(context.getString(R.string.authentication_failed));
            return true;
        }
        if (!profile.exists() || !Boolean.TRUE.equals(profile.get("accountDeleted"))) return false;
        if (context.getApplicationContext() instanceof SoccerApp app) {
            app.stopPresenceAfterAccountDeletion();
        }
        firebaseAuth.signOut();
        if (PendingLoginSuccess.attempt(context, uid) != null) PendingLoginSuccess.clear(context);
        SharedPreferences prefs = context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE);
        if (uid.equals(prefs.getString("uid", null))) {
            prefs.edit().remove("uid").remove("email").remove("nickname").remove("method")
                    .remove("facebookId").remove("facebookName").remove("facebookPhotoUrl")
                    .remove("fcmToken").remove(SoccerApp.FCM_INSTALLATION_ID_PREF).apply();
        }
        // Do not restore/delete the server tombstone or alter another account.
        notifyLoginFailure(callback, context.getString(R.string.login_profile_deleted), method,
                "profile_read", new com.google.firebase.auth.FirebaseAuthException(
                        "ERROR_PROFILE_DELETED", "Deleted profile"));
        return true;
    }

    public interface LoginCallback {
        void onLoginSuccess();

        void onLoginFailure(String message);
    }

    public interface ResetPasswordCallback {
        void onResetPasswordSuccess();

        void onResetPasswordFailure(String message);
    }

    public interface LinkCallback {
        void onLinkSuccess();

        void onLinkFailure(String message);
    }

    public void loginWithProvider(Activity activity, String providerId, @Nullable String nickname, LoginCallback callback) {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                ": Starting provider login. providerId=" + providerId + ", nickname=" + nickname);
        OAuthProvider.Builder provider = OAuthProvider.newBuilder(providerId);
        firebaseAuth.startActivityForSignInWithProvider(activity, provider.build())
                .addOnSuccessListener(authResult -> {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                            ": signInWithProvider success");
                    AnalyticsUserIdentity.sync(context);
                    if (analyticsManager != null) analyticsManager.trackAuthenticationSucceeded(
                            providerId, authResult.getAdditionalUserInfo() != null && authResult.getAdditionalUserInfo().isNewUser());
                    String uid = authResult.getUser().getUid();
                    String email = authResult.getUser().getEmail();
                    
                    // Extract Facebook-specific data if this is a Facebook login
                    String facebookId = null;
                    String facebookName = null;
                    String facebookPhotoUrl = null;
                    
                    if ("facebook.com".equals(providerId) && authResult.getUser() != null) {
                        for (com.google.firebase.auth.UserInfo profile : authResult.getUser().getProviderData()) {
                            if ("facebook.com".equals(profile.getProviderId())) {
                                facebookId = profile.getUid();
                                facebookName = profile.getDisplayName();
                                if (profile.getPhotoUrl() != null) {
                                    facebookPhotoUrl = profile.getPhotoUrl().toString();
                                }
                                break;
                            }
                        }
                    }
                    
                    // Make Facebook data final for lambda capture
                    final String finalFacebookId = facebookId;
                    final String finalFacebookName = facebookName;
                    final String finalFacebookPhotoUrl = facebookPhotoUrl;

                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    db.collection("users").document(uid).get(Source.SERVER)
                            .addOnSuccessListener(doc -> {
                                if (rejectDeletedProfile(doc, uid, providerId, callback)) return;
                                String existingNick = doc.getString("nickname");
                                Map<String, Object> data = new HashMap<>();
                                if (email != null) data.put("email", email);
                                data.put("method", providerId);
                                String langCode = LanguageManager.getCurrentLanguageCode(context);
                                data.put("language", langCode);
                                
                                // Add Facebook-specific data if this is a Facebook login
                                if ("facebook.com".equals(providerId)) {
                                    if (finalFacebookId != null) data.put("facebookId", finalFacebookId);
                                    if (finalFacebookName != null) data.put("facebookName", finalFacebookName);
                                    if (finalFacebookPhotoUrl != null) data.put("facebookPhotoUrl", finalFacebookPhotoUrl);
                                }

                                String nicknameToStore;
                                if (existingNick == null || existingNick.isEmpty()) {
                                    if (nickname != null && !nickname.isEmpty()) {
                                        data.put("nickname", nickname);
                                        data.put("nicknameLowercase", nickname.toLowerCase());
                                        nicknameToStore = nickname;
                                    } else {
                                        nicknameToStore = null;
                                    }
                                } else {
                                    nicknameToStore = existingNick;
                                }
                                final String finalNickname = nicknameToStore;

                                if (doc.exists()) {
                                    db.collection("users").document(uid).set(data, SetOptions.merge())
                                            .addOnCompleteListener(task -> {
                                                if (!task.isSuccessful()) {
                                                    notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                    return;
                                                }
                                                storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                                                        ": login success uid=" + uid + ", nickname=" +
                                                        (finalNickname != null ? finalNickname : "null"));
                                                notifyLoginSuccess(callback, providerId);
                                            });
                                } else {
                                    // Create-or-update without wiping existing fields like `nickname`
                                    db.collection("users").document(uid).set(data, SetOptions.merge())
                                            .addOnCompleteListener(task -> {
                                                if (!task.isSuccessful()) {
                                                    notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                    return;
                                                }
                                                storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                                                        ": login success uid=" + uid + ", nickname=" +
                                                        (finalNickname != null ? finalNickname : "null"));
                                                notifyLoginSuccess(callback, providerId);
                                            });
                                }
                            })
                            .addOnFailureListener(e -> {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                                        ": failed to read user data", e);
                                notifyLoginFailure(callback, e.getMessage(), providerId, "profile_read", e);
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithProvider" +
                            ": signInWithProvider FAILED", e);
                    String errorMessage = e.getMessage();
                    if (errorMessage != null && errorMessage.contains("package certificate hash")) {
                        String signatureInfo = getSigningCertificateHashes();
                        Log.e("TAG_Soccer", getClass().getSimpleName() +
                                ": package certificate hash error. " + signatureInfo);
                        errorMessage = "Google sign-in misconfigured. Add the app signing SHA-1/" +
                                "SHA-256 certificate hashes in Firebase for package " +
                                context.getPackageName() + ".";
                    }
                    notifyLoginFailure(callback, errorMessage, providerId, "authentication", e);
                });
    }

    @SuppressWarnings("deprecation")
    private String getSigningCertificateHashes() {
        try {
            PackageManager packageManager = context.getPackageManager();
            if (packageManager == null) {
                return "PackageManager unavailable";
            }
            String packageName = context.getPackageName();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo packageInfo = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES);
                SigningInfo signingInfo = packageInfo.signingInfo;
                if (signingInfo == null) {
                    return "SigningInfo unavailable";
                }
                Signature[] signatures = signingInfo.hasMultipleSigners()
                        ? signingInfo.getApkContentsSigners()
                        : signingInfo.getSigningCertificateHistory();
                return buildSignatureHashes(signatures);
            }
            PackageInfo packageInfo = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES);
            return buildSignatureHashes(packageInfo.signatures);
        } catch (PackageManager.NameNotFoundException e) {
            return "Package info not found";
        }
    }

    private String buildSignatureHashes(Signature[] signatures) {
        if (signatures == null || signatures.length == 0) {
            return "No signatures available";
        }
        StringBuilder builder = new StringBuilder("Signing cert hashes: ");
        for (int i = 0; i < signatures.length; i++) {
            if (i > 0) {
                builder.append(" | ");
            }
            builder.append("SHA-1=").append(getDigest(signatures[i].toByteArray(), "SHA-1"));
            builder.append(", SHA-256=").append(getDigest(signatures[i].toByteArray(), "SHA-256"));
        }
        return builder.toString();
    }

    private String getDigest(byte[] data, String algorithm) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance(algorithm);
            byte[] digest = messageDigest.digest(data);
            return toHex(digest);
        } catch (NoSuchAlgorithmException e) {
            return "n/a";
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            hexString.append(String.format(Locale.US, "%02X", b));
        }
        return hexString.toString();
    }

    /**
     * Fetch the real Facebook profile photo URL using the access token
     * @param facebookId The Facebook user ID
     * @param accessToken The Facebook access token
     * @return CompletableFuture<String> The real photo URL or null if failed
     */
    private CompletableFuture<String> fetchRealFacebookPhotoUrl(String facebookId, String accessToken) {
        return CompletableFuture.supplyAsync(() -> {
            if (facebookId == null || accessToken == null) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".fetchRealFacebookPhotoUrl: Missing facebookId or accessToken");
                return null;
            }

            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .build();

            String url = "https://graph.facebook.com/v20.0/" + facebookId + "/picture"
                    + "?type=large&redirect=0&access_token=" + accessToken;

            Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String responseBody = response.body().string();
                    JSONObject jsonResponse = new JSONObject(responseBody);
                    
                    if (jsonResponse.has("data")) {
                        JSONObject data = jsonResponse.getJSONObject("data");
                        if (data.has("url") && data.has("is_silhouette")) {
                            boolean isSilhouette = data.getBoolean("is_silhouette");
                            String photoUrl = data.getString("url");
                            
                            if (!isSilhouette && photoUrl != null && !photoUrl.isEmpty()) {
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".fetchRealFacebookPhotoUrl: Got real photo URL: " + photoUrl);
                                return photoUrl;
                            } else {
                                Log.w("TAG_Soccer", getClass().getSimpleName() + ".fetchRealFacebookPhotoUrl: Photo is silhouette or URL is empty");
                            }
                        }
                    }
                } else {
                    Log.w("TAG_Soccer", getClass().getSimpleName() + ".fetchRealFacebookPhotoUrl: HTTP error: " + response.code());
                }
            } catch (Exception e) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".fetchRealFacebookPhotoUrl: Failed to fetch real photo URL", e);
            }
            
            // Return fallback URL if the Graph API call failed
            return "https://graph.facebook.com/" + facebookId + "/picture";
        });
    }

    public void loginWithFacebookToken(String token, @Nullable String nickname, LoginCallback callback) {
        AuthCredential credential = FacebookAuthProvider.getCredential(token);
        firebaseAuth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    String providerId = "facebook.com";
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                            ": signInWithCredential success");
                    AnalyticsUserIdentity.sync(context);
                    if (analyticsManager != null) analyticsManager.trackAuthenticationSucceeded(
                            providerId, authResult.getAdditionalUserInfo() != null && authResult.getAdditionalUserInfo().isNewUser());
                    String uid = authResult.getUser().getUid();
                    String email = authResult.getUser().getEmail();
                    
                    // Extract Facebook-specific data from provider info
                    String facebookId = null;
                    String facebookName = null;
                    String facebookPhotoUrl = null;
                    
                    if (authResult.getUser() != null) {
                        for (com.google.firebase.auth.UserInfo profile : authResult.getUser().getProviderData()) {
                            if ("facebook.com".equals(profile.getProviderId())) {
                                facebookId = profile.getUid();
                                facebookName = profile.getDisplayName();
                                // Don't use profile.getPhotoUrl() - it returns the generic URL
                                // We'll fetch the real URL using the access token below
                                break;
                            }
                        }
                    }
                    
                    // Make Facebook data final for lambda capture
                    final String finalFacebookId = facebookId;
                    final String finalFacebookName = facebookName;
                    
                    // Fetch real Facebook photo URL using access token
                    CompletableFuture<String> photoUrlFuture = (finalFacebookId != null) 
                            ? fetchRealFacebookPhotoUrl(finalFacebookId, token)
                            : CompletableFuture.completedFuture(null);
                    
                    photoUrlFuture.thenAccept(realPhotoUrl -> {
                        final String finalFacebookPhotoUrl = realPhotoUrl;
                        
                        // Log extracted Facebook data for debugging
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken: extracted Facebook data - ID: " 
                                + (finalFacebookId != null ? finalFacebookId : "null") 
                                + ", Name: " + (finalFacebookName != null ? finalFacebookName : "null") 
                                + ", Photo: " + (finalFacebookPhotoUrl != null ? finalFacebookPhotoUrl : "null"));

                        FirebaseFirestore db = FirebaseFirestore.getInstance();
                        db.collection("users").document(uid).get(Source.SERVER)
                                .addOnSuccessListener(doc -> {
                                    if (rejectDeletedProfile(doc, uid, providerId, callback)) return;
                                    String existingNick = doc.getString("nickname");
                                    Map<String, Object> data = new HashMap<>();
                                    if (email != null) data.put("email", email);
                                    data.put("method", providerId);
                                    String langCode = LanguageManager.getCurrentLanguageCode(context);
                                    data.put("language", langCode);
                                    
                                    // Add Facebook-specific data
                                    if (finalFacebookId != null) data.put("facebookId", finalFacebookId);
                                    if (finalFacebookName != null) data.put("facebookName", finalFacebookName);
                                    if (finalFacebookPhotoUrl != null) data.put("facebookPhotoUrl", finalFacebookPhotoUrl);

                                    String nicknameToStore;
                                    if (existingNick == null || existingNick.isEmpty()) {
                                        if (nickname != null && !nickname.isEmpty()) {
                                            data.put("nickname", nickname);
                                            data.put("nicknameLowercase", nickname.toLowerCase());
                                            nicknameToStore = nickname;
                                        } else {
                                            nicknameToStore = null;
                                        }
                                    } else {
                                        nicknameToStore = existingNick;
                                    }
                                    final String finalNickname = nicknameToStore;

                                    if (doc.exists()) {
                                        db.collection("users").document(uid).set(data, SetOptions.merge())
                                                .addOnCompleteListener(task -> {
                                                    if (!task.isSuccessful()) {
                                                        notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                        return;
                                                    }
                                                    storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                    ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                                            ": login success uid=" + uid + ", nickname=" +
                                                            (finalNickname != null ? finalNickname : "null"));
                                                    notifyLoginSuccess(callback, "facebook");
                                                });
                                    } else {
                                        db.collection("users").document(uid).set(data, SetOptions.merge())
                                                .addOnCompleteListener(task -> {
                                                    if (!task.isSuccessful()) {
                                                        notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                        return;
                                                    }
                                                    storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                    ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                                            ": login success uid=" + uid + ", nickname=" +
                                                            (finalNickname != null ? finalNickname : "null"));
                                                    notifyLoginSuccess(callback, "facebook");
                                                });
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                            ": failed to read user data", e);
                                    notifyLoginFailure(callback, e.getMessage(), "facebook", "profile_read", e);
                                });
                    }).exceptionally(ex -> {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken: Failed to fetch Facebook photo URL", ex);
                        // Continue with login even if photo URL fetch fails - just use null
                        final String finalFacebookPhotoUrl = null;
                        
                        FirebaseFirestore db = FirebaseFirestore.getInstance();
                        db.collection("users").document(uid).get(Source.SERVER)
                                .addOnSuccessListener(doc -> {
                                    if (rejectDeletedProfile(doc, uid, providerId, callback)) return;
                                    String existingNick = doc.getString("nickname");
                                    Map<String, Object> data = new HashMap<>();
                                    if (email != null) data.put("email", email);
                                    data.put("method", providerId);
                                    String langCode = LanguageManager.getCurrentLanguageCode(context);
                                    data.put("language", langCode);
                                    
                                    // Add Facebook-specific data
                                    if (finalFacebookId != null) data.put("facebookId", finalFacebookId);
                                    if (finalFacebookName != null) data.put("facebookName", finalFacebookName);
                                    if (finalFacebookPhotoUrl != null) data.put("facebookPhotoUrl", finalFacebookPhotoUrl);

                                    String nicknameToStore;
                                    if (existingNick == null || existingNick.isEmpty()) {
                                        if (nickname != null && !nickname.isEmpty()) {
                                            data.put("nickname", nickname);
                                            data.put("nicknameLowercase", nickname.toLowerCase());
                                            nicknameToStore = nickname;
                                        } else {
                                            nicknameToStore = null;
                                        }
                                    } else {
                                        nicknameToStore = existingNick;
                                    }
                                    final String finalNickname = nicknameToStore;

                                    if (doc.exists()) {
                                        db.collection("users").document(uid).set(data, SetOptions.merge())
                                                .addOnCompleteListener(task -> {
                                                    if (!task.isSuccessful()) {
                                                        notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                        return;
                                                    }
                                                    storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                    ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                                            ": login success uid=" + uid + ", nickname=" +
                                                            (finalNickname != null ? finalNickname : "null"));
                                                    notifyLoginSuccess(callback, "facebook");
                                                });
                                    } else {
                                        db.collection("users").document(uid).set(data, SetOptions.merge())
                                                .addOnCompleteListener(task -> {
                                                    if (!task.isSuccessful()) {
                                                        notifyLoginFailure(callback, "Could not save user profile", providerId, "profile_write", task.getException());
                                                        return;
                                                    }
                                                    storeUserData(uid, email != null ? email : "", finalNickname != null ? finalNickname : "", providerId, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl);
                                                    ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                                            ": login success uid=" + uid + ", nickname=" +
                                                            (finalNickname != null ? finalNickname : "null"));
                                                    notifyLoginSuccess(callback, "facebook");
                                                });
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                                            ": failed to read user data", e);
                                    notifyLoginFailure(callback, e.getMessage(), "facebook", "profile_read", e);
                                });
                        return null;
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginWithFacebookToken" +
                            ": signInWithCredential FAILED", e);
                    notifyLoginFailure(callback, e.getMessage(), "facebook", "credential_exchange", e);
                });
    }

    private void storeUserData(String uid, String email, String nickname, String method) {
        context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE)
                .edit()
                .putString("uid", uid)
                .putString("email", email)
                .putString("nickname", nickname)
                .putString("method", method)
                .apply();
    }

    private void storeUserData(String uid, String email, String nickname, String method, 
                              String facebookId, String facebookName, String facebookPhotoUrl) {
        SharedPreferences.Editor editor = context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE)
                .edit()
                .putString("uid", uid)
                .putString("email", email)
                .putString("nickname", nickname)
                .putString("method", method);
        
        // Store Facebook-specific data if available
        if (facebookId != null) {
            editor.putString("facebookId", facebookId);
        }
        if (facebookName != null) {
            editor.putString("facebookName", facebookName);
        }
        if (facebookPhotoUrl != null) {
            editor.putString("facebookPhotoUrl", facebookPhotoUrl);
        }
        
        editor.apply();
    }

    public void loginUser(String email, String password, LoginCallback callback) {
        if (analyticsManager != null) analyticsManager.trackLoginAttempt("email");
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (firebaseAuth.getCurrentUser() != null) {
                            boolean isVerified = firebaseAuth.getCurrentUser().isEmailVerified();
                            String uid = firebaseAuth.getCurrentUser().getUid();
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginUser" + ": User UID: " + uid);
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginUser" + ": Email Verified: " + isVerified);

                            if (isVerified) {
                                AnalyticsUserIdentity.sync(context);
                                if (analyticsManager != null) analyticsManager.trackAuthenticationSucceeded("email", false);
                                FirebaseFirestore db = FirebaseFirestore.getInstance();
                                // Always fetch the latest data directly from the server so that
                                // a stale or missing cache entry doesn't cause us to miss an
                                // existing nickname and prompt the user unnecessarily.
                                NicknameProfileLoader.load(db.collection("users").document(uid))
                                        .addOnSuccessListener(doc -> {
                                            if (rejectDeletedProfile(doc, uid, "email", callback)) return;
                                            String nickname = doc.getString("nickname");
                                            // Always record the login method as email when using this path
                                            Map<String, Object> data = new HashMap<>();
                                            data.put("method", "email");
                                            if (email != null) data.put("email", email);
                                            String langCode = LanguageManager.getCurrentLanguageCode(context);
                                            data.put("language", langCode);
                                            db.collection("users").document(uid).set(data, SetOptions.merge())
                                                    .addOnFailureListener(e -> reportAuthFailure("email", "profile_write", e));

                                            // Preserve any previously-saved nickname instead of overwriting it
                                            SharedPreferences p = context.getSharedPreferences(
                                                    LanguageManager.PREFS_FILE,
                                                    Context.MODE_PRIVATE);
                                            String currentNick = p.getString("nickname", "");

                                            storeUserData(uid,
                                                    email,
                                                    (nickname != null && !nickname.isEmpty())
                                                            ? nickname
                                                            : currentNick,
                                                    "email");
                                            ((SoccerApp) context.getApplicationContext())
                                                    .enableFcmAutoInit();
                                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginUser" +
                                                    ": login success uid=" + uid + ", nickname=" +
                                                    (nickname != null ? nickname : "null"));
                                            notifyLoginSuccess(callback, "email");
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginUser" + ": ⚠️ Failed to load nickname from Firestore", e);
                                            // Important: don't overwrite prefs with an empty nickname.
                                            // Keep existing prefs; MenuActivity will do a fresh fetch.
                                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginUser" +
                                                    ": login success uid=" + uid + ", nickname=null");
                                            notifyLoginSuccess(callback, "email");
                                        });
                            } else {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginUser" + ": Email is NOT verified, signing out...");
                                firebaseAuth.signOut();
                                notifyLoginFailure(callback, context.getString(R.string.please_verify_email_before_login), "email", "email_not_verified", null);
                            }
                        } else {
                            Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginUser" + ": firebaseAuth.getCurrentUser() is NULL after signIn!");
                            notifyLoginFailure(callback, context.getString(R.string.authentication_failed), "email", "missing_user", null);
                        }
                    } else {
                        notifyLoginFailure(callback, Objects.requireNonNull(task.getException()).getMessage(), "email", "authentication", task.getException());
                    }
                });
    }


    public void registerUser(String email, String password) {
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        AnalyticsUserIdentity.sync(context);
                        if (analyticsManager != null) analyticsManager.trackAccountCreated();
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".registerUser" + ": User registered: " + Objects.requireNonNull(firebaseAuth.getCurrentUser()).getEmail());
                        Toast.makeText(context, SafeStringFormatter.safeGetString(context, R.string.registered_as, firebaseAuth.getCurrentUser().getEmail()), Toast.LENGTH_SHORT).show();

                        ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                        // Store basic user data in Firestore
                        String uid = firebaseAuth.getCurrentUser().getUid();
                        FirebaseFirestore db = FirebaseFirestore.getInstance();

                        Map<String, Object> userData = new HashMap<>();
                        userData.put("email", email); // optional

                        userData.put("blockInviteFriend", false); // new field for blocking invites

                        userData.put("method", "email");

                        String langCode = LanguageManager.getCurrentLanguageCode(context);
                        userData.put("language", langCode);

                        db.collection("users").document(uid).set(userData, SetOptions.merge())
                                .addOnFailureListener(e -> {
                                    reportAuthFailure("email", "registration_profile_write", e);
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".registerUser" + ": Failed to save user data: " + e.getMessage());
                                });


                        // Send verification email
                        firebaseAuth.getCurrentUser().sendEmailVerification()
                                .addOnCompleteListener(verifyTask -> {
                                    if (verifyTask.isSuccessful()) {
                                        new AlertDialog.Builder(context)
                                                .setTitle(R.string.verification_email_sent)
                                                .setMessage(R.string.check_email_to_verify)
                                                .setPositiveButton(R.string.ok, (dialog, which) -> {
                                                    // Close the current activity
                                                    firebaseAuth.signOut();
                                                    ((Activity) context).finish();
                                                })
                                                .show();
                                    } else {
                                        reportAuthFailure("email", "verification_email", verifyTask.getException());
                                        String error = verifyTask.getException() != null
                                                ? verifyTask.getException().getMessage()
                                                : "Unknown error";
                                        new AlertDialog.Builder(context)
                                                .setTitle(R.string.email_verification_failed)
                                                .setMessage(SafeStringFormatter.safeGetString(context, R.string.could_not_send_verification_email, error))
                                                .setPositiveButton(R.string.ok, null)
                                                .show();
                                    }
                                });

                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Unknown error occurred";
                        reportAuthFailure("email", "registration", task.getException());
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".registerUser" + ": Registration failed: " + errorMsg);
                        new AlertDialog.Builder(context)
                                .setTitle(R.string.registration_failed_title)
                                .setMessage(errorMsg)
                                .setPositiveButton(R.string.ok, null)
                                .show();
                    }
                });
    }

    public void resetPassword(String email, ResetPasswordCallback callback) {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".resetPassword" +
                ": Starting password reset for email: " + email);

        firebaseAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".resetPassword" +
                                ": Password reset email sent successfully for: " + email);
                        callback.onResetPasswordSuccess();
                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Unknown error occurred";
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".resetPassword" +
                                ": Password reset failed for: " + email + ", error: " + errorMsg);
                        reportAuthFailure("email", "password_reset", task.getException());
                        callback.onResetPasswordFailure(errorMsg);
                    }
                });
    }

    public void loginAnonymously(LoginCallback callback) {
        if (analyticsManager != null) analyticsManager.trackLoginAttempt("anonymous");
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                ": Starting anonymous login");

        firebaseAuth.signInAnonymously()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = firebaseAuth.getCurrentUser();
                        if (user != null) {
                            AnalyticsUserIdentity.sync(context);
                            if (analyticsManager != null) analyticsManager.trackAuthenticationSucceeded("anonymous",
                                    task.getResult() != null && task.getResult().getAdditionalUserInfo() != null
                                            && task.getResult().getAdditionalUserInfo().isNewUser());
                            String uid = user.getUid();
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                    ": Anonymous login successful");

                            FirebaseFirestore db = FirebaseFirestore.getInstance();
                            
                            // Check if user document already exists
                            db.collection("users").document(uid).get(Source.SERVER)
                                    .addOnSuccessListener(doc -> {
                                        if (rejectDeletedProfile(doc, uid, "anonymous", callback)) return;
                                        Map<String, Object> data = new HashMap<>();
                                        data.put("method", "anonymous");
                                        String langCode = LanguageManager.getCurrentLanguageCode(context);
                                        data.put("language", langCode);
                                        data.put("blockInviteFriend", false);

                                        // Create-or-update without wiping existing fields like `nickname`
                                        db.collection("users").document(uid).set(data, SetOptions.merge())
                                                .addOnSuccessListener(unused -> {
                                                    ((SoccerApp) context.getApplicationContext()).enableFcmAutoInit();
                                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                                            ": Anonymous user document created/updated successfully");
                                                    notifyLoginSuccess(callback, "anonymous");
                                                })
                                                .addOnFailureListener(e -> {
                                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                                            ": " + AnonymousAuthDiagnostic.from("profile_write", e).breadcrumb());
                                                    notifyLoginFailure(callback, "Failed to setup user profile: " + e.getMessage(), "anonymous", "profile_write", e);
                                                });
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                                ": " + AnonymousAuthDiagnostic.from("profile_read", e).breadcrumb());
                                        notifyLoginFailure(callback, "Failed to verify user profile: " + e.getMessage(), "anonymous", "profile_read", e);
                                    });
                        } else {
                            Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                    ": Anonymous login succeeded but user is null");
                            notifyLoginFailure(callback, "Authentication failed - user is null", "anonymous", "missing_user", null);
                        }
                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Unknown error occurred";
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".loginAnonymously" +
                                ": " + AnonymousAuthDiagnostic.from("authentication", task.getException()).breadcrumb());
                        notifyLoginFailure(callback, errorMsg, "anonymous", "authentication", task.getException());
                    }
                });
    }

    /**
     * Link anonymous account with email/password credentials
     */
    public void linkWithEmailPassword(String email, String password, LinkCallback callback) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            callback.onLinkFailure(context.getString(R.string.not_logged_in));
            return;
        }
        if (!currentUser.isAnonymous()) {
            // Linking already succeeded before a failed email send. Retry delivery, not linking.
            if (!currentUser.isEmailVerified() && email.equalsIgnoreCase(currentUser.getEmail())) {
                sendLinkedVerificationEmail(currentUser, callback);
            } else {
                callback.onLinkFailure(context.getString(R.string.credential_already_associated));
            }
            return;
        }

        Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithEmailPassword: Starting email link process");

        AuthCredential credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, password);
        
        currentUser.linkWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithEmailPassword: Link successful");
                    
                    // Update user document with new method and email
                    updateUserDocumentAfterLink("email", email, null, null, null, new LinkCallback() {
                        @Override public void onLinkSuccess() {
                            sendLinkedVerificationEmail(currentUser, callback);
                        }
                        @Override public void onLinkFailure(String message) {
                            callback.onLinkFailure(message);
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithEmailPassword: Link failed", e);
                    
                    if (e instanceof com.google.firebase.auth.FirebaseAuthUserCollisionException) {
                        // Account already exists - use the specific error message from strings
                        callback.onLinkFailure(context.getString(R.string.credential_already_associated));
                    } else {
                        callback.onLinkFailure(e.getMessage() != null ? e.getMessage() : "Unknown error occurred");
                    }
                });
    }

    private void sendLinkedVerificationEmail(FirebaseUser user, LinkCallback callback) {
        FirebaseUser active = firebaseAuth.getCurrentUser();
        if (active == null || !active.getUid().equals(user.getUid())) {
            callback.onLinkFailure(context.getString(R.string.not_logged_in));
            return;
        }
        user.sendEmailVerification().addOnCompleteListener(task -> {
            FirebaseUser current = firebaseAuth.getCurrentUser();
            if (current == null || !current.getUid().equals(user.getUid())) {
                callback.onLinkFailure(context.getString(R.string.not_logged_in));
                return;
            }
            if (task.isSuccessful()) {
                callback.onLinkSuccess();
            } else {
                reportAuthFailure("email", "verification_email", task.getException());
                String error = task.getException() != null ? task.getException().getMessage()
                        : context.getString(R.string.email_verification_failed);
                callback.onLinkFailure(SafeStringFormatter.safeGetString(context,
                        R.string.could_not_send_verification_email, error));
            }
        });
    }

    /**
     * Link anonymous account with provider (Google, Facebook, Microsoft)
     */
    public void linkWithProvider(Activity activity, String providerId, LinkCallback callback) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null || !currentUser.isAnonymous()) {
            callback.onLinkFailure("User must be signed in anonymously to link account");
            return;
        }

        Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithProvider: Starting " + providerId + " link process");

        if ("facebook.com".equals(providerId)) {
            linkWithFacebook(activity, callback);
        } else {
            linkWithOAuthProvider(activity, providerId, callback);
        }
    }

    /**
     * Link with Facebook using Facebook SDK
     * Note: This requires the calling activity to have a CallbackManager and handle onActivityResult
     */
    public void linkWithFacebook(Activity activity, com.facebook.CallbackManager callbackManager, LinkCallback callback) {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Starting Facebook account linking");
        
        // Check if Facebook SDK is initialized
        if (!com.facebook.FacebookSdk.isInitialized()) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Facebook SDK not initialized");
            callback.onLinkFailure("Facebook SDK not initialized");
            return;
        }

        FacebookLoginHelper.logIn(
            activity, callbackManager,
            new com.facebook.FacebookCallback<com.facebook.login.LoginResult>() {
                @Override
                public void onSuccess(com.facebook.login.LoginResult result) {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Facebook login successful, proceeding with account linking");
                    
                    String accessToken = result.getAccessToken().getToken();
                    AuthCredential credential = FacebookAuthProvider.getCredential(accessToken);
                    
                    FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                    if (currentUser == null) {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: No current user found");
                        callback.onLinkFailure("No user signed in");
                        return;
                    }
                    
                    // Link the Facebook credential to the current anonymous user
                    currentUser.linkWithCredential(credential)
                        .addOnSuccessListener(authResult -> {
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Account linking successful");
                            
                            // Extract Facebook data from the linked account
                            String facebookId = null;
                            String facebookName = null;
                            String facebookPhotoUrl = null;
                            String email = authResult.getUser().getEmail();
                            
                            for (com.google.firebase.auth.UserInfo profile : authResult.getUser().getProviderData()) {
                                if ("facebook.com".equals(profile.getProviderId())) {
                                    facebookId = profile.getUid();
                                    facebookName = profile.getDisplayName();
                                    // We'll fetch the real photo URL later
                                    break;
                                }
                            }
                            
                            // Make Facebook data final for lambda capture
                            final String finalFacebookId = facebookId;
                            final String finalFacebookName = facebookName;
                            
                            // Fetch real Facebook photo URL using access token
                            CompletableFuture<String> photoUrlFuture = (finalFacebookId != null) 
                                    ? fetchRealFacebookPhotoUrl(finalFacebookId, accessToken)
                                    : CompletableFuture.completedFuture(null);
                            
                            photoUrlFuture.thenAccept(realPhotoUrl -> {
                                final String finalFacebookPhotoUrl = realPhotoUrl;
                                
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: extracted Facebook data - ID: " 
                                        + (finalFacebookId != null ? finalFacebookId : "null") 
                                        + ", Name: " + (finalFacebookName != null ? finalFacebookName : "null") 
                                        + ", Photo: " + (finalFacebookPhotoUrl != null ? finalFacebookPhotoUrl : "null"));
                                
                                // Update user document with Facebook data
                                updateUserDocumentAfterLink("facebook.com", email, finalFacebookId, finalFacebookName, finalFacebookPhotoUrl, callback);
                            }).exceptionally(ex -> {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Failed to fetch Facebook photo URL", ex);
                                // Continue with linking even if photo URL fetch fails
                                updateUserDocumentAfterLink("facebook.com", email, finalFacebookId, finalFacebookName, null, callback);
                                return null;
                            });
                        })
                        .addOnFailureListener(e -> {
                            Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Account linking failed", e);
                            if (e instanceof com.google.firebase.auth.FirebaseAuthUserCollisionException) {
                                callback.onLinkFailure(context.getString(R.string.credential_already_associated));
                            } else {
                                callback.onLinkFailure(e.getMessage() != null ? e.getMessage() : "Unknown error occurred");
                            }
                        });
                }

                @Override
                public void onCancel() {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Facebook login cancelled by user");
                    callback.onLinkFailure("Login cancelled");
                }

                @Override
                public void onError(com.facebook.FacebookException error) {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Facebook login error", error);
                    callback.onLinkFailure(error.getMessage());
                }
            }
        );
    }

    private void linkWithFacebook(Activity activity, LinkCallback callback) {
        // This is a fallback method that tries to get the CallbackManager from LinkAccountActivity
        // For a cleaner approach, activities should call linkWithFacebook(activity, callbackManager, callback) directly
        
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Attempting to get CallbackManager from activity");
        
        try {
            if (activity instanceof LinkAccountActivity) {
                LinkAccountActivity linkActivity = (LinkAccountActivity) activity;
                linkWithFacebook(activity, linkActivity.getCallbackManager(), callback);
            } else {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Activity is not LinkAccountActivity, cannot get CallbackManager");
                callback.onLinkFailure("Internal error: incorrect activity type for Facebook linking");
            }
        } catch (Exception e) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithFacebook: Failed to get CallbackManager", e);
            callback.onLinkFailure("Internal error: failed to initialize Facebook linking");
        }
    }

    private void linkWithOAuthProvider(Activity activity, String providerId, LinkCallback callback) {
        OAuthProvider.Builder provider = OAuthProvider.newBuilder(providerId);
        
        // Set scopes based on provider
        if ("google.com".equals(providerId)) {
            provider.setScopes(java.util.Arrays.asList("email", "profile"));
        } else if ("microsoft.com".equals(providerId)) {
            provider.setScopes(java.util.Arrays.asList("email", "profile"));
        }

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            callback.onLinkFailure("User not signed in");
            return;
        }

        currentUser.startActivityForLinkWithProvider(activity, provider.build())
                .addOnSuccessListener(authResult -> {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".linkWithOAuthProvider: " + providerId + " link successful");
                    updateUserDocumentAfterLink(providerId, authResult.getUser().getEmail(), null, null, null, callback);
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".linkWithOAuthProvider: " + providerId + " link failed", e);
                    if (e instanceof com.google.firebase.auth.FirebaseAuthUserCollisionException) {
                        callback.onLinkFailure(context.getString(R.string.credential_already_associated));
                    } else {
                        callback.onLinkFailure(e.getMessage() != null ? e.getMessage() : "Unknown error occurred");
                    }
                });
    }

    private String getProviderDisplayName(String providerId) {
        switch (providerId) {
            case "google.com":
                return "Google";
            case "microsoft.com":
                return "Microsoft";
            case "facebook.com":
                return "Facebook";
            default:
                return "provider";
        }
    }

    private void updateUserDocumentAfterLink(String method, String email, String facebookId, String facebookName, String facebookPhotoUrl, LinkCallback callback) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            callback.onLinkFailure("User not found after linking");
            return;
        }

        String uid = user.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Get current user document to preserve existing data
        db.collection("users").document(uid).get(Source.SERVER)
                .addOnSuccessListener(doc -> {
                    Map<String, Object> updateData = new HashMap<>();
                    updateData.put("method", method);
                    
                    if (email != null) {
                        updateData.put("email", email);
                    }
                    
                    // Add Facebook data if provided
                    if (facebookId != null) updateData.put("facebookId", facebookId);
                    if (facebookName != null) updateData.put("facebookName", facebookName);
                    if (facebookPhotoUrl != null) updateData.put("facebookPhotoUrl", facebookPhotoUrl);
                    
                    String langCode = LanguageManager.getCurrentLanguageCode(context);
                    updateData.put("language", langCode);

                    // Update user document, preserving existing fields like nickname
                    db.collection("users").document(uid).set(updateData, SetOptions.merge())
                            .addOnSuccessListener(v -> {
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".updateUserDocumentAfterLink: User document updated successfully");
                                
                                // Update local preferences
                                SharedPreferences.Editor editor = context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE).edit();
                                editor.putString("method", method);
                                if (email != null) {
                                    editor.putString("email", email);
                                }
                                if (facebookId != null) {
                                    editor.putString("facebookId", facebookId);
                                }
                                if (facebookName != null) {
                                    editor.putString("facebookName", facebookName);
                                }
                                if (facebookPhotoUrl != null) {
                                    editor.putString("facebookPhotoUrl", facebookPhotoUrl);
                                }
                                editor.apply();
                                
                                // Track games played before signup for anonymous users who convert
                                if (analyticsManager != null) {
                                    SharedPreferences prefs = context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE);
                                    int gamesPlayed = prefs.getInt("games_played_as_anonymous", 0);
                                    analyticsManager.trackGamesPlayedBeforeSignup(gamesPlayed, method);
                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".updateUserDocumentAfterLink: Tracked games_played_before_signup=" + gamesPlayed);
                                }
                                
                                callback.onLinkSuccess();
                            })
                            .addOnFailureListener(e -> {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".updateUserDocumentAfterLink: Failed to update user document", e);
                                callback.onLinkFailure("Failed to update user profile: " + e.getMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".updateUserDocumentAfterLink: Failed to fetch user document", e);
                    callback.onLinkFailure("Failed to fetch user profile: " + e.getMessage());
                });
    }
}

/*
 * Derived from Yandex VOT API integration by Jav1x and anddea.
 * Original project: https://github.com/anddea/revanced-patches
 * Licensed under GNU GPL v3.0. Original attribution retained; modified for NewTube, 2026.
 */
package com.newtube.mobile.yavot;

import android.content.Context;
import androidx.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Minimal direct Yandex VOT API client. All methods are blocking and MUST be called
 * from a worker thread. It deliberately does not log credentials, signatures or URLs.
 */
public final class YandexVotApiClient {
    public static final int STATUS_FAILED=0, STATUS_FINISHED=1, STATUS_WAITING=2,
            STATUS_LONG_WAITING=3, STATUS_PART_CONTENT=5, STATUS_AUDIO_REQUESTED=6,
            STATUS_SESSION_REQUIRED=7;
    private static final String HOST="https://api.browser.yandex.ru";
    private static final String HMAC_KEY="bt8xH3VOlb4mqf0nqAibnDOoiPlXsisf";
    private static final String VERSION="26.4.1.1026";
    private static final String MODULE="video-translation";
    private static final String UA="Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 YaBrowser/26.4.1.1026 Safari/537.36";
    private static final int CONNECT_MS=15000, READ_MS=30000;
    private final Context context;
    private String sessionUuid, sessionSecret;
    private long sessionExpires;
    public static final class Result {
        public final int status, remainingTime;
        public final String audioUrl, translationId, message;
        Result(int s,String u,int t,String id,String m){status=s;audioUrl=u;remainingTime=t;translationId=id;message=m;}
    }
    public YandexVotApiClient(Context c){context=c.getApplicationContext();}

    public synchronized Result requestTranslation(String videoUrl,double duration,String sourceLang,
            String targetLang,String title,boolean firstRequest) throws IOException {
        if(!ensureSession()) throw new IOException("Unable to create Yandex VOT session");
        String token=YandexVotConfig.getOAuthToken(context);
        byte[] body=YandexVotProtobuf.encodeTranslationRequest(videoUrl,firstRequest,
                duration>0?duration:310,sourceLang==null?"":sourceLang,targetLang,title,token.length()>0);
        byte[] response=api("/video-translation/translate",body,"POST",token);
        if(response==null||response.length==0) throw new IOException("Empty Yandex VOT response");
        YandexVotProtobuf.TranslationResponse r=YandexVotProtobuf.decodeTranslationResponse(response);
        if(r.status==STATUS_SESSION_REQUIRED){invalidateSession();if(ensureSession()){
            response=api("/video-translation/translate",body,"POST",token);
            r=YandexVotProtobuf.decodeTranslationResponse(response);
        }}
        return new Result(r.status,r.url,r.remainingTime,r.translationId,r.message);
    }
    public synchronized boolean sendAudio(String videoUrl,String translationId,String fileId,byte[] audio) throws IOException {
        byte[] body=YandexVotProtobuf.encodeAudioRequest(translationId,videoUrl,fileId,audio);
        return api("/video-translation/audio",body,"PUT","")!=null;
    }
    public synchronized boolean sendPartialAudio(String videoUrl,String translationId,String fileId,
            int parts,int version,int chunk,byte[] audio) throws IOException {
        byte[] body=YandexVotProtobuf.encodePartialAudioRequest(translationId,videoUrl,fileId,parts,version,chunk,audio);
        return api("/video-translation/audio",body,"PUT","")!=null;
    }
    public synchronized void sendEmptyAudio(String videoUrl,String translationId) throws IOException {
        api("/video-translation/audio",YandexVotProtobuf.encodeEmptyAudioRequest(translationId,videoUrl),"PUT",
                YandexVotConfig.getOAuthToken(context));
    }
    private boolean ensureSession() throws IOException {
        if(sessionSecret!=null&&System.currentTimeMillis()<sessionExpires-30000)return true;
        String uuid=UUID.randomUUID().toString().replace("-","").toUpperCase(Locale.US);
        String path="/session/create";
        byte[] body=YandexVotProtobuf.encodeSessionRequest(uuid,MODULE);
        String tokenData=uuid+":"+path+":"+VERSION;
        HttpURLConnection c=(HttpURLConnection)new URL(HOST+path).openConnection();
        try{
            c.setRequestMethod("POST");c.setConnectTimeout(CONNECT_MS);c.setReadTimeout(READ_MS);c.setDoOutput(true);
            c.setRequestProperty("Accept","application/x-protobuf");c.setRequestProperty("Content-Type","application/x-protobuf");
            c.setRequestProperty("User-Agent",UA);c.setRequestProperty("X-Ya-Summary-Token",hmac(tokenData.getBytes(StandardCharsets.UTF_8))+":"+tokenData);
            c.setRequestProperty("X-Ya-Summary-Sk","");c.setFixedLengthStreamingMode(body.length);
            try(OutputStream o=c.getOutputStream()){o.write(body);}
            if(c.getResponseCode()!=200) return false;
            YandexVotProtobuf.SessionResponse r=YandexVotProtobuf.decodeSessionResponse(readAll(c.getInputStream()));
            if(r.secretKey==null||r.secretKey.isEmpty())return false;
            sessionUuid=uuid;sessionSecret=r.secretKey;sessionExpires=System.currentTimeMillis()+(r.expires>0?r.expires*1000L:3600000L);
            return true;
        }finally{c.disconnect();}
    }
    private byte[] api(String path,byte[] body,String method,String oauth) throws IOException {
        if(sessionUuid==null&&!ensureSession())throw new IOException("No VOT session");
        String tokenData=sessionUuid+":"+path+":"+VERSION;
        HttpURLConnection c=(HttpURLConnection)new URL(HOST+path).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(CONNECT_MS);c.setReadTimeout(READ_MS);c.setDoOutput(true);
            c.setRequestProperty("Accept","application/x-protobuf");c.setRequestProperty("Accept-Language","en");
            c.setRequestProperty("Content-Type","application/x-protobuf");c.setRequestProperty("User-Agent",UA);
            c.setRequestProperty("Vtrans-Signature",hmac(body));
            c.setRequestProperty("Sec-Vtrans-Token",hmac(tokenData.getBytes(StandardCharsets.UTF_8))+":"+tokenData);
            if(sessionSecret!=null)c.setRequestProperty("Sec-Vtrans-Sk",sessionSecret);
            if(oauth!=null&&!oauth.isEmpty())c.setRequestProperty("Authorization","OAuth "+oauth);
            c.setFixedLengthStreamingMode(body.length);
            try(OutputStream o=c.getOutputStream()){o.write(body);}
            int code=c.getResponseCode();
            if(code!=200)return null;
            return readAll(c.getInputStream());
        }finally{c.disconnect();}
    }
    private static String hmac(byte[] data) {
        try{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(HMAC_KEY.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            byte[] b=m.doFinal(data);StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.US,"%02x",x&255));return s.toString();
        }catch(NoSuchAlgorithmException|InvalidKeyException e){throw new IllegalStateException(e);}
    }
    private static byte[] readAll(InputStream in)throws IOException{
        try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[16384];int n;while((n=input.read(b))!=-1)out.write(b,0,n);return out.toByteArray();
        }
    }
    private void invalidateSession(){sessionUuid=null;sessionSecret=null;sessionExpires=0;}
}
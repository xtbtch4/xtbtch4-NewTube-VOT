/*
 * Derived from Yandex VOT protobuf work by Jav1x and anddea.
 * Original project: https://github.com/anddea/revanced-patches
 * Licensed under GNU General Public License v3.0.
 * Modified and ported to NewTube by NewTube YaVoT maintainers, 2026.
 * Preserve this attribution and GPL-3.0 notices in derivative distributions.
 */
package com.newtube.mobile.yavot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Minimal manual protobuf codec for Yandex Video Translation API. */
public final class YandexVotProtobuf {
    private static final int VARINT=0, FIXED64=1, BYTES=2;
    private YandexVotProtobuf() {}

    public static final class TranslationResponse {
        public String url, translationId, language, message;
        public double duration;
        public int status, remainingTime=-1;
    }
    public static final class SessionResponse {
        public String secretKey;
        public int expires;
    }

    public static byte[] encodeSessionRequest(String uuid,String module) {
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        str(o,1,uuid); str(o,2,module); return o.toByteArray();
    }
    public static byte[] encodeTranslationRequest(String url,boolean first,double duration,
            String source,String target,String title,boolean live) {
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        str(o,3,url); bool(o,5,first); dbl(o,6,duration); num(o,7,1);
        str(o,8,source); bool(o,9,false); num(o,10,0); str(o,14,target);
        num(o,15,1); num(o,16,2); bool(o,18,live);
        if(title!=null&&!title.isEmpty()) str(o,19,title);
        return o.toByteArray();
    }
    public static byte[] encodeAudioRequest(String id,String url,String fileId,byte[] audio) {
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        str(o,1,id); str(o,2,url);
        ByteArrayOutputStream info=new ByteArrayOutputStream(); str(info,1,fileId);
        if(audio!=null&&audio.length>0) msg(info,2,audio);
        msg(o,6,info.toByteArray()); return o.toByteArray();
    }
    public static byte[] encodePartialAudioRequest(String id,String url,String fileId,
            int parts,int version,int chunk,byte[] audio) {
        ByteArrayOutputStream o=new ByteArrayOutputStream(); str(o,1,id); str(o,2,url);
        ByteArrayOutputStream buffer=new ByteArrayOutputStream(); num(buffer,1,chunk); msg(buffer,2,audio);
        ByteArrayOutputStream info=new ByteArrayOutputStream(); msg(info,1,buffer.toByteArray());
        num(info,2,parts); str(info,3,fileId); num(info,4,version); msg(o,4,info.toByteArray());
        return o.toByteArray();
    }
    public static byte[] encodeEmptyAudioRequest(String id,String url) {
        return encodeAudioRequest(id,url,"web_api_get_all_generating_urls_data_from_iframe",new byte[0]);
    }
    public static TranslationResponse decodeTranslationResponse(byte[] b) {
        TranslationResponse r=new TranslationResponse(); int p=0;
        while(p<b.length){ int[] t=read(b,p); int tag=t[0]; p=t[1]; int f=tag>>>3,w=tag&7;
            if(f==2&&w==FIXED64){r.duration=readDouble(b,p);p+=8;continue;}
            if((f==1||f==7||f==8||f==9)&&w==BYTES){
                int[] n=read(b,p);p=n[1]; if(n[0]<0||p+n[0]>b.length) throw new IllegalArgumentException("Bad protobuf length");
                String s=new String(b,p,n[0],StandardCharsets.UTF_8);p+=n[0];
                if(f==1)r.url=s;else if(f==7)r.translationId=s;else if(f==8)r.language=s;else r.message=s;continue;
            }
            if((f==4||f==5)&&w==VARINT){int[] n=read(b,p);p=n[1];if(f==4)r.status=n[0];else r.remainingTime=n[0];continue;}
            p=skip(b,p,w);
        } return r;
    }
    public static SessionResponse decodeSessionResponse(byte[] b) {
        SessionResponse r=new SessionResponse();int p=0;
        while(p<b.length){int[] t=read(b,p);int tag=t[0];p=t[1];int f=tag>>>3,w=tag&7;
            if(f==1&&w==BYTES){int[] n=read(b,p);p=n[1];if(n[0]<0||p+n[0]>b.length)throw new IllegalArgumentException("Bad protobuf length");r.secretKey=new String(b,p,n[0],StandardCharsets.UTF_8);p+=n[0];}
            else if(f==2&&w==VARINT){int[] n=read(b,p);r.expires=n[0];p=n[1];}
            else p=skip(b,p,w);
        }return r;
    }
    private static void str(ByteArrayOutputStream o,int f,String s){msg(o,f,s.getBytes(StandardCharsets.UTF_8));}
    private static void msg(ByteArrayOutputStream o,int f,byte[] b){tag(o,f,BYTES);raw(o,b.length);o.write(b,0,b.length);}
    private static void num(ByteArrayOutputStream o,int f,int v){tag(o,f,VARINT);raw(o,v);}
    private static void bool(ByteArrayOutputStream o,int f,boolean v){num(o,f,v?1:0);}
    private static void dbl(ByteArrayOutputStream o,int f,double v){tag(o,f,FIXED64);byte[] b=ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(v).array();o.write(b,0,b.length);}
    private static void tag(ByteArrayOutputStream o,int f,int w){raw(o,(f<<3)|w);}
    private static void raw(ByteArrayOutputStream o,int v){long n=v&0xffffffffL;while(n>127){o.write((int)(n&127)|128);n>>>=7;}o.write((int)n);}
    private static int[] read(byte[] b,int p){int v=0,s=0;while(p<b.length&&s<35){int x=b[p++]&255;v|=(x&127)<<s;if((x&128)==0)return new int[]{v,p};s+=7;}throw new IllegalArgumentException("Malformed protobuf varint");}
    private static double readDouble(byte[] b,int p){if(p<0||p+8>b.length)throw new IllegalArgumentException("Truncated protobuf double");return ByteBuffer.wrap(b,p,8).order(ByteOrder.LITTLE_ENDIAN).getDouble();}
    private static int skip(byte[] b,int p,int w){switch(w){case VARINT:return read(b,p)[1];case FIXED64:if(p+8>b.length)throw new IllegalArgumentException("Truncated protobuf");return p+8;case BYTES:int[] n=read(b,p);if(n[0]<0||n[1]+n[0]>b.length)throw new IllegalArgumentException("Truncated protobuf");return n[1]+n[0];case 5:if(p+4>b.length)throw new IllegalArgumentException("Truncated protobuf");return p+4;default:throw new IllegalArgumentException("Unsupported protobuf wire type "+w);}}
}
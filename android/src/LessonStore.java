package online.mintea.teaenglish;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.AtomicFile;
import android.util.Base64;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Serve a single verified snapshot. Installation switches the pointer only after all files arrive. */
final class LessonStore {
    static final String ORIGIN="https://appassets.androidplatform.net";
    static final String SERVER="https://teaenglish.mintea.online/";
    static final int MAX_FILE=16*1024*1024;
    private final Context context;
    private final PublicKey signer;
    private final AtomicFile pointer;
    private final File objects;
    private final Release builtIn;
    volatile Release active;
    final long build;
    final String appVersion;

    static final class Release {
        final int revision, minBuild, apkBuild;
        final String version, notes, apkLink, apkSha256, apkVersion;
        final long apkBytes;
        final Map<String,String> files=new HashMap<>();
        final byte[] document;
        Release(byte[] data,PublicKey key) throws Exception {
            document=data;
            JSONObject wrapper=new JSONObject(new String(data,"UTF-8"));
            String payload=wrapper.getString("payload");
            Signature check=Signature.getInstance("SHA256withRSA");
            check.initVerify(key);
            check.update(payload.getBytes("UTF-8"));
            if(!check.verify(Base64.decode(wrapper.getString("signature"),Base64.DEFAULT)))
                throw new SecurityException("Invalid release signature");
            JSONObject o=new JSONObject(payload);
            revision=o.getInt("revision");
            version=o.getString("version");
            minBuild=o.getInt("minBuild");
            apkBuild=o.getInt("apkBuild");
            apkLink=o.optString("apkLink","");
            apkSha256=o.optString("apkSha256","");
            apkBytes=o.optLong("apkBytes",0);
            apkVersion=o.optString("apkVersion",version);
            notes=o.getString("notes");
            JSONObject entries=o.getJSONObject("files");
            for(Iterator<String> it=entries.keys();it.hasNext();){
                String path=it.next(), sha=entries.getString(path);
                if(!path.matches("index[.]html|styles[.]css|android/device[.](css|js)|audio/[a-zA-Z0-9_-]+[.]mp3|lessons/[a-zA-Z0-9_-]+[.]webp")
                        || !sha.matches("[0-9a-f]{64}")) throw new IOException("Unexpected content");
                files.put(path,sha);
            }
            for(String required:new String[]{"index.html","styles.css","android/device.js","android/device.css"})
                if(!files.containsKey(required)) throw new IOException("Incomplete channel");
        }
    }

    LessonStore(Context app) throws Exception {
        context=app;
        android.content.pm.PackageInfo pkg=app.getPackageManager().getPackageInfo(
                app.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        build=pkg.getLongVersionCode();
        appVersion=pkg.versionName;
        byte[] cert=pkg.signingInfo.getApkContentsSigners()[0].toByteArray();
        signer=CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert)).getPublicKey();
        pointer=new AtomicFile(new File(context.getFilesDir(),"channel"));
        objects=new File(context.getFilesDir(),"lessons");
        if(!objects.isDirectory()&&!objects.mkdirs()) throw new IOException("Storage");
        builtIn=new Release(read(app.getAssets().open("tea-release.json"),MAX_FILE),signer);
        active=builtIn;
        if(pointer.getBaseFile().exists()){
            try {
                Release installed=new Release(pointer.readFully(),signer);
                if(installed.revision>builtIn.revision && installed.minBuild<=build){
                    for(String path:installed.files.keySet()){
                        if(!local(installed,path) && !verified(installed.files.get(path)))throw new IOException("Missing content");
                    }
                    active=installed;
                }
            } catch(Exception damaged){ pointer.delete(); }
        }
    }

    private static byte[] read(InputStream input,int limit) throws IOException {
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))!=-1;){
                if(out.size()+n>limit)throw new IOException("Too large");
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }

    private static String digest(byte[] data) throws Exception {
        StringBuilder hex=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(data)){
            hex.append(Character.forDigit((b&255)>>>4,16)).append(Character.forDigit(b&15,16));
        }
        return hex.toString();
    }
    private boolean local(Release release,String path){
        return release.files.get(path).equals(builtIn.files.get(path));
    }
    private boolean verified(String sha) throws Exception {
        File f=new File(objects,sha);
        return f.isFile() && digest(read(new FileInputStream(f),MAX_FILE)).equals(sha);
    }
    private byte[] fetch(String path,int limit) throws IOException {
        HttpsURLConnection c=(HttpsURLConnection)new URL(SERVER+path).openConnection();
        try{
            c.setConnectTimeout(9000);
            c.setReadTimeout(18000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control","no-cache");
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            return read(c.getInputStream(),limit);
        } finally { c.disconnect(); }
    }
    Release latest() throws Exception {
        return new Release(fetch("tea-release.json?check="+System.currentTimeMillis(),1024*1024),signer);
    }
    void install(Release r) throws Exception {
        if(r.revision<=active.revision || r.minBuild>build)throw new IOException("Wrong release");
        long size=0;
        for(Map.Entry<String,String> item:r.files.entrySet()){
            String path=item.getKey(), sha=item.getValue();
            if(local(r,path)||verified(sha))continue;
            byte[] data=fetch(path+"?v="+sha,MAX_FILE);
            size+=data.length;
            if(size>96L*1024*1024 || !digest(data).equals(sha))throw new IOException("Incorrect file");
            File temp=File.createTempFile("part",".tmp",objects);
            try {
                try(FileOutputStream out=new FileOutputStream(temp)){out.write(data);out.getFD().sync();}
                if(!temp.renameTo(new File(objects,sha)))throw new IOException("Storage");
            } finally {temp.delete();}
        }
        FileOutputStream out=pointer.startWrite();
        try {out.write(r.document);pointer.finishWrite(out);}
        catch(IOException err){pointer.failWrite(out);throw err;}
        active=r;
    }
    void clearUnused(){
        File[] disk=objects.listFiles();
        if(disk!=null) for(File f:disk)if(!active.files.containsValue(f.getName()))f.delete();
    }
    WebResourceResponse serve(WebResourceRequest req){
        try {
            if(!req.getUrl().toString().startsWith(ORIGIN+"/")||!"GET".equals(req.getMethod()))return missing();
            String path=req.getUrl().getPath().substring(1);
            if(path.isEmpty())path="index.html";
            Release r=active;
            if(!r.files.containsKey(path))return missing();
            byte[] bytes=read(local(r,path)?context.getAssets().open("web/"+path):
                    new FileInputStream(new File(objects,r.files.get(path))),MAX_FILE);
            Map<String,String> headers=new HashMap<>();
            headers.put("Cache-Control","no-store");
            String type;
            if(path.equals("index.html")){
                type="text/html";
                headers.put("Content-Security-Policy","default-src 'none'; frame-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; media-src 'self' blob:; connect-src 'self'; form-action 'none'; base-uri 'none'");
                String html=new String(bytes,"UTF-8");
                html=html.replace("</head>","<link rel=\"stylesheet\" href=\"android/device.css\"><script src=\"android/device.js\"></script></head>");
                bytes=html.getBytes("UTF-8");
            }else if(path.endsWith(".js"))type="application/javascript";
            else if(path.endsWith(".css"))type="text/css";
            else if(path.endsWith(".mp3"))type="audio/mpeg";
            else type="image/webp";
            int begin=0,end=bytes.length-1;
            boolean partial=false;
            if(type.equals("audio/mpeg")){
                headers.put("Accept-Ranges","bytes");
                String range=req.getRequestHeaders().get("Range");
                if(range!=null&&range.matches("bytes=[0-9]+-[0-9]*")){
                    int dash=range.indexOf('-');
                    begin=Integer.parseInt(range.substring(6,dash));
                    if(dash+1<range.length())end=Math.min(end,Integer.parseInt(range.substring(dash+1)));
                    if(begin>end)return missing();
                    partial=true;
                    headers.put("Content-Range","bytes "+begin+"-"+end+"/"+bytes.length);
                }
            }
            headers.put("Content-Length",String.valueOf(end-begin+1));
            return new WebResourceResponse(type,type.startsWith("text")||type.endsWith("javascript")?"UTF-8":null,
                partial?206:200,partial?"Partial Content":"OK",headers,new ByteArrayInputStream(bytes,begin,end-begin+1));
        }catch(Exception error){return missing();}
    }
    private static WebResourceResponse missing(){
        return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));
    }
}

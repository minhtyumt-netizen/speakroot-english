package online.mintea.teaenglish;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.IntConsumer;
import javax.net.ssl.HttpsURLConnection;

/** Download only a newer TeaEnglish release listed by the signed channel. */
final class ApkUpdate {
    private static final String RELEASES =
        "https://github.com/minhtyumt-netizen/speakroot-english/releases/download/";
    private static final long LIMIT=128L*1024*1024;
    private final LessonStore.Release release;
    private final long installed;
    private volatile boolean cancelled;

    ApkUpdate(LessonStore.Release release,long installed){
        this.release=release;
        this.installed=installed;
    }

    boolean valid(){
        return release.apkBuild>installed && release.apkBuild>=release.minBuild &&
            release.apkBytes>0 && release.apkBytes<=LIMIT &&
            release.apkSha256.matches("[0-9a-f]{64}") &&
            release.apkVersion.matches("[0-9]+[.][0-9]+[.][0-9]+") &&
            release.apkLink.equals(RELEASES+"v"+release.apkVersion+"/TeaEnglish-v"+release.apkVersion+".apk");
    }
    void cancel(){cancelled=true;}
    private void ensureActive() throws InterruptedIOException {
        if(cancelled || Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    private HttpsURLConnection connect() throws IOException {
        URL url=new URL(release.apkLink);
        for(int hops=0;hops<=4;hops++){
            ensureActive();
            String host=url.getHost();
            if(!"https".equals(url.getProtocol()) || url.getUserInfo()!=null || url.getPort()!=-1 ||
               !("github.com".equals(host)||"release-assets.githubusercontent.com".equals(host)||
                 "objects.githubusercontent.com".equals(host)))throw new IOException("Invalid download origin");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Accept-Encoding","identity");
            try{
                int status=c.getResponseCode();
                if(status==200)return c;
                String dest=c.getHeaderField("Location");
                if(dest==null || (status!=301 && status!=302 && status!=303 && status!=307 && status!=308))
                    throw new IOException("HTTP "+status);
                url=new URL(url,dest);
            }catch(IOException e){c.disconnect();throw e;}
            c.disconnect();
        }
        throw new IOException("Too many redirects");
    }
    private void fetch(File target,IntConsumer progress) throws Exception {
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        HttpsURLConnection c=connect();
        long size=0;
        try(InputStream in=c.getInputStream(); FileOutputStream out=new FileOutputStream(target)){
            byte[] buf=new byte[32768];
            int last=-1;
            for(int n;(n=in.read(buf))!=-1;){
                ensureActive();
                size+=n;
                if(size>release.apkBytes)throw new SecurityException("Oversize APK");
                hash.update(buf,0,n);
                out.write(buf,0,n);
                int percent=(int)(100*size/release.apkBytes);
                if(percent!=last){progress.accept(percent);last=percent;}
            }
            out.getFD().sync();
        }finally{c.disconnect();}
        ensureActive();
        StringBuilder hex=new StringBuilder();
        for(byte b:hash.digest())
            hex.append(Character.forDigit((b&255)>>>4,16)).append(Character.forDigit(b&15,16));
        if(size!=release.apkBytes || !release.apkSha256.equals(hex.toString()))
            throw new SecurityException("APK integrity");
    }
    File prepare(Context app,IntConsumer progress) throws Exception {
        if(!valid())throw new SecurityException("Bad release metadata");
        File dir=new File(app.getCacheDir(),"updates");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Missing cache");
        File temp=File.createTempFile("partial-",".apk",dir);
        File ready=new File(dir,"tea-"+release.apkBuild+"-"+release.apkSha256+".apk");
        try{
            fetch(temp,progress);
            PackageManager pm=app.getPackageManager();
            PackageInfo before=pm.getPackageInfo(app.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
            PackageInfo after=pm.getPackageArchiveInfo(temp.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
            if(after==null || !app.getPackageName().equals(after.packageName) ||
               after.getLongVersionCode()!=release.apkBuild || after.getLongVersionCode()<=before.getLongVersionCode() ||
               !release.apkVersion.equals(after.versionName) || after.signingInfo==null ||
               !Arrays.equals(before.signingInfo.getApkContentsSigners(),after.signingInfo.getApkContentsSigners()))
                throw new SecurityException("Wrong Android package");
            ensureActive();
            if(!temp.renameTo(ready))throw new IOException("Cannot stage update");
            return ready;
        } finally{temp.delete();}
    }
    static void clean(Context app,long installed){
        File[] files=new File(app.getCacheDir(),"updates").listFiles();
        if(files==null)return;
        for(File f:files){
            String name=f.getName();
            boolean current=name.matches("tea-[0-9]{1,10}-[a-f0-9]{64}[.]apk") &&
                Long.parseLong(name.split("-")[1])<=installed;
            if(current || f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
        }
    }
}

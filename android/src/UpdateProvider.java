package online.mintea.teaenglish;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Non-exported. Only grant read access to one verified APK for the system installer. */
public final class UpdateProvider extends ContentProvider {
    static final String APK_TYPE="application/vnd.android.package-archive";
    static Uri uri(File file){
        return Uri.parse("content://online.mintea.teaenglish.updates/"+file.getName());
    }
    private File resolve(Uri uri){
        String name=uri.getLastPathSegment();
        if(name==null || !name.matches("tea-[0-9]{1,10}-[a-f0-9]{64}[.]apk"))
            throw new SecurityException();
        File file=new File(new File(getContext().getCacheDir(),"updates"),name);
        if(!uri.equals(uri(file)))throw new SecurityException();
        return file;
    }
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){resolve(uri);return APK_TYPE;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!"r".equals(mode))throw new SecurityException();
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] fields,String selection,String[] args,String order){
        File file=resolve(uri);
        if(fields==null)fields=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(fields);
        MatrixCursor.RowBuilder row=cursor.newRow();
        for(String key:fields){
            if(OpenableColumns.DISPLAY_NAME.equals(key))row.add("TeaEnglish.apk");
            else if(OpenableColumns.SIZE.equals(key))row.add(file.length());
            else row.add(null);
        }
        return cursor;
    }
    @Override public Uri insert(Uri uri,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String where,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String where,String[] a){throw new UnsupportedOperationException();}
}

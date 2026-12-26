package online.mintea.teaenglish;

import android.content.*;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import java.util.*;
import java.util.function.Consumer;
import org.json.JSONObject;

final class Voice {
    private final Context app;
    private final Consumer<String> eval;
    private final Handler ui=new Handler(Looper.getMainLooper());
    final boolean available;
    private TextToSpeech tts;
    private boolean initialized,failed,dead;
    private Runnable queued;
    private SpeechRecognizer mic;

    Voice(Context activity,Consumer<String> sink){
        app=activity.getApplicationContext();
        eval=sink;
        available=SpeechRecognizer.isRecognitionAvailable(app);
        tts=new TextToSpeech(app,result->ui.post(()->{
            if(dead)return;
            failed=result!=TextToSpeech.SUCCESS;
            initialized=true;
            if(queued!=null){queued.run();queued=null;}
        }));
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            @Override public void onStart(String id){}
            @Override public void onDone(String id){speechEnd(id,true);}
            @Override public void onError(String id){speechEnd(id,false);}
        });
    }
    private void speechEnd(String id,boolean ok){
        eval.accept("window.TeaDevice?.speechEnd("+JSONObject.quote(id)+","+ok+")");
    }
    void say(int id,String text,String language,float speed){
        if(!initialized){queued=()->say(id,text,language,speed);return;}
        String token=String.valueOf(id);
        if(failed||tts.setLanguage("en-GB".equals(language)?Locale.UK:Locale.US)<0){
            speechEnd(token,false);return;
        }
        tts.setSpeechRate(Math.min(1.5f,Math.max(.5f,speed)));
        if(tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,token)==TextToSpeech.ERROR)speechEnd(token,false);
    }
    void quiet(){
        queued=null;
        if(initialized&&!failed)tts.stop();
    }
    private void callback(String ticket,String kind,String value){
        eval.accept("window.TeaDevice?.hear("+JSONObject.quote(ticket.split(":")[0])+","+
            JSONObject.quote(kind)+","+JSONObject.quote(value)+")");
    }
    void denied(String ticket){callback(ticket,"error","not-allowed");}
    void listen(String ticket){
        stop(true);quiet();
        try{
            final SpeechRecognizer current=SpeechRecognizer.createSpeechRecognizer(app);
            mic=current;
            Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,ticket.split(":")[1]);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
            current.setRecognitionListener(new RecognitionListener(){
                @Override public void onReadyForSpeech(Bundle b){if(mic==current)callback(ticket,"ready","");}
                @Override public void onResults(Bundle b){
                    if(mic!=current)return;
                    ArrayList<String> list=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(list==null||list.isEmpty())onError(SpeechRecognizer.ERROR_NO_MATCH);
                    else {callback(ticket,"result",list.get(0));stop(true);}
                }
                @Override public void onError(int code){
                    if(mic!=current)return;
                    String error;
                    switch(code){
                        case SpeechRecognizer.ERROR_NO_MATCH:
                        case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:error="no-speech";break;
                        case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:error="not-allowed";break;
                        case SpeechRecognizer.ERROR_NETWORK:
                        case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:error="network";break;
                        default:error="audio-capture";
                    }
                    callback(ticket,"error",error);stop(true);
                }
                @Override public void onBeginningOfSpeech(){}
                @Override public void onRmsChanged(float rms){}
                @Override public void onBufferReceived(byte[] buf){}
                @Override public void onEndOfSpeech(){}
                @Override public void onPartialResults(Bundle b){}
                @Override public void onEvent(int event,Bundle b){}
            });
            current.startListening(intent);
        }catch(RuntimeException e){stop(true);callback(ticket,"error","audio-capture");}
    }
    void stop(boolean abort){
        if(mic==null)return;
        if(abort){SpeechRecognizer current=mic;mic=null;current.cancel();current.destroy();}
        else mic.stopListening();
    }
    void pause(){quiet();stop(true);}
    void destroy(){dead=true;pause();tts.shutdown();}
}

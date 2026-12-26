// Loaded only by the Android shell, before the learning app starts.
(() => {
  'use strict';
  const native=window.TeaAndroid;
  if(!native)return;
  const el=id=>document.getElementById(id);
  const storage='tea_device_v1';
  let preferences={theme:0,motion:true,full:false,haptics:true};
  try{Object.assign(preferences,JSON.parse(localStorage.getItem(storage)||'{}'));}catch{}
  let id=0,reading,listener,ui,micPermission;
  class Recognizer {
    start(){
      listener=this;
      this.id=++id;
      native.listen(this.id,this.lang==='en-GB');
    }
    stop(){if(listener===this)native.stopListening(false);}
    abort(){if(listener===this){listener=null;native.stopListening(true);}}
  }
  const synth={
    getVoices:()=>[],
    speak(utterance){
      reading={utterance,id:++id};
      if(utterance.role && typeof native.sayRole==='function')
        native.sayRole(id,utterance.text,utterance.lang,utterance.rate,utterance.role);
      else native.say(id,utterance.text,utterance.lang,utterance.rate);
    },
    cancel(){
      if(!reading)return;
      const old=reading;
      reading=null;
      native.quiet();
      old.utterance.onerror?.();
    }
  };
  const toneRules=[];
  function refreshTheme(){
    const dark=preferences.theme===2 || (preferences.theme===0 && native.dark());
    document.documentElement.dataset.teaTone=dark?'dark':'light';
    for(const rule of toneRules)rule.media.mediaText=dark?'all':'not all';
    document.documentElement.classList.toggle('tea-still',!preferences.motion);
    native.appearance(preferences.theme,preferences.full,preferences.motion);
  }
  function createSettings(){
    const btn=document.createElement('button');
    btn.id='tea-cog';
    btn.setAttribute('aria-label','Cài đặt ứng dụng');
    btn.innerHTML='<svg aria-hidden="true" width="23" height="23" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"><path d="M10 2h4l.6 2.4 2.4 1.4 2.3-.7 2 3.6-1.7 1.8v3l1.7 1.8-2 3.6-2.3-.7-2.4 1.4L14 22h-4l-.6-2.4L7 18.2l-2.3.7-2-3.6 1.7-1.8v-3L2.7 8.7l2-3.6 2.3.7 2.4-1.4z"/><circle cx="12" cy="12" r="3.6"/></svg>';
    document.querySelector('.tea-actions').append(btn);
    const sheet=document.createElement('dialog');
    sheet.id='tea-device';
    sheet.setAttribute('aria-labelledby','device-title');
    sheet.innerHTML=`<div class="device-title"><h2 id="device-title">Cài đặt</h2><button aria-label="Đóng cài đặt" id="device-close">✕</button></div>
      <section class="device-brand"><img alt="" src="./lessons/tea-00.webp"><div><b>TeaEnglish</b>
      <small id="device-version"></small></div></section>
      <h3>Giao diện</h3>
      <div class="device-group">
        <label>Chủ đề<select id="device-theme"><option value="0">Hệ thống</option><option value="1">Sáng</option><option value="2">Tối AMOLED</option></select></label>
        <label>Hiệu ứng chuyển động<input id="device-motion" type="checkbox"></label>
        <label>Toàn màn hình<input id="device-full" type="checkbox"></label>
        <label>Rung khi trả lời<input id="device-haptics" type="checkbox"></label>
      </div>
      <h3>Âm thanh</h3>
      <div class="device-group">
        <button id="device-voice">Giọng và tốc độ <b id="device-speed"></b></button>
        <label>Tự đọc từ mới<input id="device-auto" type="checkbox"></label>
      </div>
      <h3>Dữ liệu trên máy</h3>
      <div class="device-group"><button id="device-clean">Dọn bộ nhớ đệm <span>›</span></button></div>
      <p>Tiến độ chỉ lưu trên máy này. Dọn bộ nhớ đệm vẫn giữ bài học và tiến độ. Gỡ ứng dụng sẽ xóa dữ liệu.</p>
      <h3>Cập nhật phần mềm</h3>
      <div class="device-group"><button id="device-check">Kiểm tra cập nhật <span>›</span></button>
      <details><summary>Lịch sử cập nhật</summary><p id="device-history"></p></details></div>
      <p>TeaEnglish tự kiểm tra khi bạn mở ứng dụng. Bạn chọn khi nào tải bản mới. Android sẽ hỏi xác nhận trước khi cài.</p>`;
    document.body.appendChild(sheet);
    el('device-version').textContent='Ứng dụng '+native.version()+' · Bài học '+native.lessons();
    el('device-history').textContent=native.lessons()+' · '+native.notes()+
      (['1.0.0','1.1.0'].includes(native.lessons())?'':'\n1.1.0 · Học mẫu trước khi luyện tập, thêm ngữ pháp và hội thoại hai giọng.')+
      (native.lessons()==='1.0.0'?'':'\n1.0.0 · Phát hành TeaEnglish cho Android.');
    for(const key of ['theme','full','motion','haptics']){
      const control=el('device-'+key);
      const prop=key==='theme'?'value':'checked';
      control[prop]=preferences[key];
      control.onchange=()=>{
        preferences[key]=key==='theme'?Number(control.value):control.checked;
        localStorage.setItem(storage,JSON.stringify(preferences));
        refreshTheme();
        if(key==='haptics'&&control.checked)native.feedback(true);
      };
    }
    el('device-auto').onchange=e=>ui.setQuiet(!e.target.checked);
    el('device-close').onclick=()=>sheet.close();
    el('device-check').onclick=()=>native.checkUpdates();
    el('device-clean').onclick=()=>native.clearCache();
    el('device-voice').onclick=()=>{sheet.close();ui.voice();};
    btn.onclick=()=>{
      const s=ui.settings();
      el('device-auto').checked=!s.topicQuiet;
      el('device-speed').textContent=(s.accent==='en-GB'?'UK':'US')+' · '+s.speed+'× ›';
      sheet.showModal();
      sheet.scrollTop=0;
    };
  }

  window.TeaDevice={
    synth,Recognizer:native.canRecognize()?Recognizer:null,refreshTheme,
    requestMic(){
      return new Promise(resolve=>{
        micPermission=resolve;
        native.requestMic();
      });
    },
    micAccess(granted){micPermission?.(granted);micPermission=null;},
    init(api){
      ui=api;
      for(const style of document.querySelectorAll('style')){
        for(const rule of style.sheet.cssRules){
          if(rule.media && /prefers-color-scheme:\s*dark/.test(rule.media.mediaText))toneRules.push(rule);
        }
      }
      refreshTheme();
      createSettings();
      native.ready();
    },
    back(){
      if(el('tea-device').open){el('tea-device').close();return true;}
      return ui.back();
    },
    pause(){ui?.pause();},
    speechEnd(n,ok){
      if(!reading||String(reading.id)!==n)return;
      const u=reading.utterance;
      reading=null;
      if(ok)u.onend?.();
      else {u.onerror?.();ui?.notice('Kiểm tra giọng đọc tiếng Anh trong cài đặt chuyển văn bản thành giọng nói của Android.');}
    },
    hear(n,event,value){
      if(!listener||String(listener.id)!==n)return;
      const r=listener;
      if(event==='ready'){r.onstart?.();return;}
      listener=null;
      if(event==='result')r.onresult?.({results:[[{transcript:value}]]});
      else r.onerror?.({error:value});
    },
    feedback(correct){if(preferences.haptics)native.feedback(correct);}
  };
})();

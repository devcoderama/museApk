package id.devcoderama.museapk

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.StatFs
import android.provider.MediaStore
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Activity basis untuk satu slot akun: sebuah WebView yang membuka muse.ai
 * dengan cookie store sendiri (tiap slot berjalan di prosesnya sendiri,
 * lihat Acc1Activity..Acc10Activity).
 *
 * Selain WebView utama, activity ini juga mengurus:
 * - unduhan (http / blob / data-uri) dengan log ke DownloadLog,
 * - deteksi avatar + sesi login untuk menandai slot sudah tertaut,
 * - pemantauan percakapan (notifikasi akun bila ada balasan baru),
 * - probe pemakaian/kuota lewat WebView kedua yang tersembunyi,
 * - pengiriman pesan broadcast ke composer (state machine detect ->
 *   insert -> send -> verify).
 */
@Suppress("DEPRECATION")
abstract class BaseAccountActivity : Activity() {

    companion object {
        const val ACTION_BROADCAST_RUN = "id.devcoderama.museapk.BROADCAST_RUN"
        const val ACTION_CLOSE_SLOT = "id.devcoderama.museapk.CLOSE_SLOT"
        const val EXTRA_BROADCAST_HIDDEN = "id.devcoderama.museapk.BROADCAST_HIDDEN"
        const val EXTRA_BROADCAST_JOB = "id.devcoderama.museapk.BROADCAST_JOB"
        const val EXTRA_BROADCAST_MESSAGE = "id.devcoderama.museapk.BROADCAST_MESSAGE"
        const val EXTRA_CLOSE_SLOT = "id.devcoderama.museapk.CLOSE_SLOT_N"
        const val EXTRA_PROBE_RETURN = "id.devcoderama.museapk.PROBE_RETURN"
        const val EXTRA_PROBE_USAGE = "id.devcoderama.museapk.PROBE_USAGE"
        const val EXTRA_RESET = "id.devcoderama.museapk.RESET_SLOT"

        private const val HOME_URL = "https://muse.ai"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/132.0.6834.83 Mobile Safari/537.36"

        private const val ACC_NOTIFY_COOLDOWN_MS = 300_000L
        private const val ACC_WATCH_MS = 60_000L
        private const val AVATAR_SCORE_MIN = 5
        private const val BC_DETECT_MAX_ATTEMPTS = 40
        private const val BC_INSERT_MAX_ATTEMPTS = 8
        private const val BC_INSERT_RETRY_MS = 1_500L
        private const val BC_PHASE_IDLE = 0
        private const val BC_PHASE_DETECT = 1
        private const val BC_PHASE_INSERT = 2
        private const val BC_PHASE_SEND = 3
        private const val BC_PHASE_VERIFY = 4
        private const val BC_SEND_MAX_ATTEMPTS = 18
        private const val BC_SEND_POLL_MS = 1_200L
        private const val BC_TIMEOUT_MS = 105_000L
        private const val BC_VERIFY_MAX_ATTEMPTS = 35
        private const val BC_VERIFY_POLL_MS = 1_000L
        private const val BLOB_CHUNK_BYTES = 262_144
        private const val BLOB_MAX_BYTES = 2_000_000_000L
        private const val REQ_FILE_CHOOSER = 1001
        private const val REQ_PERMISSIONS = 1002
        private const val SAVED_SUPPRESS_WINDOW_MS = 300_000L
        private const val SLOT_TOTAL = 10
        private const val USAGE_NAV_INTERVAL_MS = 1_400L
        private const val USAGE_NAV_MAX_TICKS = 25
        private const val USAGE_STALE_MS = 1_800_000L
        private const val USAGE_TIMEOUT_MS = 60_000L
        private const val WARM_CAP = 3
        private const val WARM_HEARTBEAT_MS = 40_000L

        private const val ACC_WATCH_JS = """(function(){var out={sig:'',conv:'',login:false,cmap:[]};try{var path=(location.pathname||'').toLowerCase();if(path.indexOf('login')>=0||path.indexOf('signin')>=0||path.indexOf('sign-in')>=0||path.indexOf('/auth')>=0||document.querySelector('input[type="password"]')){return JSON.stringify(out);}out.login=true;function clean(s,n){return (s||'').replace(/\s+/g,' ').trim().substring(0,n);}function nodig(s){return s.replace(/[0-9]/g,'');}var seen={},parts=[],first='';var links=document.querySelectorAll('a[href]');for(var i=0;i<links.length&&parts.length<6;i++){var a=links[i];var href=a.getAttribute('href')||'';var m=href.match(/\/(chat|c|conversation|conversations)\/([A-Za-z0-9\-_]+)/);if(!m||seen[m[2]])continue;var txt=clean(a.innerText||a.textContent||'',140);if(!txt)continue;seen[m[2]]=1;parts.push(m[2]+'='+nodig(txt));out.cmap.push([m[2],nodig(txt)]);if(!first)first=txt;}var unread='';var cand=document.querySelectorAll('[aria-label],[title]');for(var j=0;j<cand.length;j++){var lab=((cand[j].getAttribute('aria-label')||'')+' '+(cand[j].getAttribute('title')||'')).toLowerCase();if(lab.indexOf('unread')>=0||lab.indexOf('belum dibaca')>=0){unread=clean(cand[j].getAttribute('aria-label')||cand[j].textContent||'unread',40);break;}}var tail='';try{var bt=document.body?(document.body.innerText||''):'';tail=nodig(clean(bt.substring(Math.max(0,bt.length-200)),200));}catch(e){}out.sig='T:'+(document.title||'')+'|U:'+unread+'|C:'+parts.join(';;')+'|Z:'+tail;out.conv=clean(first,90);}catch(e){}return JSON.stringify(out);})()"""
        private const val BC_DETECT_JS = """var BC={visible:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';},composer:function(){var sels=['textarea[data-testid*="composer" i]','textarea[placeholder*="pesan" i]','textarea[placeholder*="message" i]','textarea[placeholder*="tulis" i]','textarea[placeholder*="tanya" i]','textarea[placeholder*="ask" i]','textarea[aria-label*="pesan" i]','textarea[aria-label*="message" i]','[contenteditable="true"][data-testid*="composer" i]','[contenteditable="true"][role="textbox"]','[contenteditable="true"][aria-label*="pesan" i]','[contenteditable="true"][aria-label*="message" i]'];for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);for(var j=0;j<els.length;j++){if(BC.visible(els[j]))return els[j];}}var tas=document.querySelectorAll('textarea'),best=null,bestY=-1;for(var k=0;k<tas.length;k++){if(!BC.visible(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;if(y>bestY){bestY=y;best=tas[k];}}if(best)return best;var ces=document.querySelectorAll('[contenteditable="true"]');best=null;bestY=-1;for(var m=0;m<ces.length;m++){if(!BC.visible(ces[m]))continue;var y2=ces[m].getBoundingClientRect().top;if(y2>bestY){bestY=y2;best=ces[m];}}return best;},isLogin:function(){var p=(location.pathname||'').toLowerCase();if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('sign-in')>=0||p.indexOf('/auth')>=0)return true;if(document.querySelector('input[type="password"]'))return true;var nodes=document.querySelectorAll('a,button');for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;},text:function(el){if(!el)return '';return (el.value!==undefined&&el.value!==null)?el.value:(el.textContent||'');},sendState:function(comp){function visAny(b){if(!b)return false;var r=b.getBoundingClientRect();if(r.width<=0||r.height<=0)return false;var st=window.getComputedStyle(b);return st.display!=='none'&&st.visibility!=='hidden';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<6&&c;i++){scopes.push(c);c=c.parentElement;}}else scopes.push(document);var disabled=false;for(var s=0;s<scopes.length;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled||!visAny(btns[j]))continue;if(!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true')return 'enabled';disabled=true;}}return disabled?'disabled':'missing';},report:function(o){try{MuseApkBroadcast.onEvent(JSON.stringify(o));}catch(e){}}};(function(){var out={step:'detect',state:'unknown',url:location.href};try{var c=BC.composer();if(c&&!c.disabled&&!c.readOnly&&c.getAttribute('aria-disabled')!=='true'){out.state='composer';}else if(BC.isLogin()){out.state='login';}}catch(e){out.err=''+e;}BC.report(out);})()"""
        private const val BC_INSERT_CHECK_JS = """var BC={visible:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';},composer:function(){var sels=['textarea[data-testid*="composer" i]','textarea[placeholder*="pesan" i]','textarea[placeholder*="message" i]','textarea[placeholder*="tulis" i]','textarea[placeholder*="tanya" i]','textarea[placeholder*="ask" i]','textarea[aria-label*="pesan" i]','textarea[aria-label*="message" i]','[contenteditable="true"][data-testid*="composer" i]','[contenteditable="true"][role="textbox"]','[contenteditable="true"][aria-label*="pesan" i]','[contenteditable="true"][aria-label*="message" i]'];for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);for(var j=0;j<els.length;j++){if(BC.visible(els[j]))return els[j];}}var tas=document.querySelectorAll('textarea'),best=null,bestY=-1;for(var k=0;k<tas.length;k++){if(!BC.visible(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;if(y>bestY){bestY=y;best=tas[k];}}if(best)return best;var ces=document.querySelectorAll('[contenteditable="true"]');best=null;bestY=-1;for(var m=0;m<ces.length;m++){if(!BC.visible(ces[m]))continue;var y2=ces[m].getBoundingClientRect().top;if(y2>bestY){bestY=y2;best=ces[m];}}return best;},isLogin:function(){var p=(location.pathname||'').toLowerCase();if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('sign-in')>=0||p.indexOf('/auth')>=0)return true;if(document.querySelector('input[type="password"]'))return true;var nodes=document.querySelectorAll('a,button');for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;},text:function(el){if(!el)return '';return (el.value!==undefined&&el.value!==null)?el.value:(el.textContent||'');},sendState:function(comp){function visAny(b){if(!b)return false;var r=b.getBoundingClientRect();if(r.width<=0||r.height<=0)return false;var st=window.getComputedStyle(b);return st.display!=='none'&&st.visibility!=='hidden';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<6&&c;i++){scopes.push(c);c=c.parentElement;}}else scopes.push(document);var disabled=false;for(var s=0;s<scopes.length;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled||!visAny(btns[j]))continue;if(!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true')return 'enabled';disabled=true;}}return disabled?'disabled':'missing';},report:function(o){try{MuseApkBroadcast.onEvent(JSON.stringify(o));}catch(e){}}};(function(){var out={step:'insertcheck',ok:false};try{var el=BC.composer();var text=__TEXT__;function norm(x){return (x||'').replace(/\s+/g,' ').trim();}out.ok=!!el&&norm(BC.text(el)).indexOf(norm(text))>=0;if(!out.ok)out.reason=el?'notapplied':'nocomposer';}catch(e){out.reason='error';out.err=''+e;}BC.report(out);})()"""
        private const val BC_INSERT_JS = """var BC={visible:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';},composer:function(){var sels=['textarea[data-testid*="composer" i]','textarea[placeholder*="pesan" i]','textarea[placeholder*="message" i]','textarea[placeholder*="tulis" i]','textarea[placeholder*="tanya" i]','textarea[placeholder*="ask" i]','textarea[aria-label*="pesan" i]','textarea[aria-label*="message" i]','[contenteditable="true"][data-testid*="composer" i]','[contenteditable="true"][role="textbox"]','[contenteditable="true"][aria-label*="pesan" i]','[contenteditable="true"][aria-label*="message" i]'];for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);for(var j=0;j<els.length;j++){if(BC.visible(els[j]))return els[j];}}var tas=document.querySelectorAll('textarea'),best=null,bestY=-1;for(var k=0;k<tas.length;k++){if(!BC.visible(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;if(y>bestY){bestY=y;best=tas[k];}}if(best)return best;var ces=document.querySelectorAll('[contenteditable="true"]');best=null;bestY=-1;for(var m=0;m<ces.length;m++){if(!BC.visible(ces[m]))continue;var y2=ces[m].getBoundingClientRect().top;if(y2>bestY){bestY=y2;best=ces[m];}}return best;},isLogin:function(){var p=(location.pathname||'').toLowerCase();if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('sign-in')>=0||p.indexOf('/auth')>=0)return true;if(document.querySelector('input[type="password"]'))return true;var nodes=document.querySelectorAll('a,button');for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;},text:function(el){if(!el)return '';return (el.value!==undefined&&el.value!==null)?el.value:(el.textContent||'');},sendState:function(comp){function visAny(b){if(!b)return false;var r=b.getBoundingClientRect();if(r.width<=0||r.height<=0)return false;var st=window.getComputedStyle(b);return st.display!=='none'&&st.visibility!=='hidden';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<6&&c;i++){scopes.push(c);c=c.parentElement;}}else scopes.push(document);var disabled=false;for(var s=0;s<scopes.length;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled||!visAny(btns[j]))continue;if(!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true')return 'enabled';disabled=true;}}return disabled?'disabled':'missing';},report:function(o){try{MuseApkBroadcast.onEvent(JSON.stringify(o));}catch(e){}}};(function(){var out={step:'insert',ok:false};try{var el=BC.composer();if(!el){out.reason='nocomposer';BC.report(out);return;}var text=__TEXT__;el.focus();if(el.tagName==='TEXTAREA'||el.tagName==='INPUT'){var proto=el.tagName==='TEXTAREA'?window.HTMLTextAreaElement.prototype:window.HTMLInputElement.prototype;var desc=Object.getOwnPropertyDescriptor(proto,'value');if(desc&&desc.set){desc.set.call(el,text);}else{el.value=text;}try{el.dispatchEvent(new InputEvent('input',{bubbles:true,cancelable:true,inputType:'insertText',data:text}));}catch(e){el.dispatchEvent(new Event('input',{bubbles:true}));}el.dispatchEvent(new Event('change',{bubbles:true}));}else{var done=false;try{var sel=window.getSelection();var range=document.createRange();range.selectNodeContents(el);sel.removeAllRanges();sel.addRange(range);done=document.execCommand('insertText',false,text);}catch(e){}if(!done){el.textContent=text;try{el.dispatchEvent(new InputEvent('input',{bubbles:true,cancelable:true,inputType:'insertText',data:text}));}catch(e){el.dispatchEvent(new Event('input',{bubbles:true}));}}}var now=BC.text(el);function norm(x){return (x||'').replace(/\s+/g,' ').trim();}out.ok=norm(now).indexOf(norm(text))>=0;if(!out.ok)out.reason='notapplied';}catch(e){out.reason='error';out.err=''+e;}BC.report(out);})()"""
        private const val BC_SEND_JS = """var BC={visible:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';},composer:function(){var sels=['textarea[data-testid*="composer" i]','textarea[placeholder*="pesan" i]','textarea[placeholder*="message" i]','textarea[placeholder*="tulis" i]','textarea[placeholder*="tanya" i]','textarea[placeholder*="ask" i]','textarea[aria-label*="pesan" i]','textarea[aria-label*="message" i]','[contenteditable="true"][data-testid*="composer" i]','[contenteditable="true"][role="textbox"]','[contenteditable="true"][aria-label*="pesan" i]','[contenteditable="true"][aria-label*="message" i]'];for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);for(var j=0;j<els.length;j++){if(BC.visible(els[j]))return els[j];}}var tas=document.querySelectorAll('textarea'),best=null,bestY=-1;for(var k=0;k<tas.length;k++){if(!BC.visible(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;if(y>bestY){bestY=y;best=tas[k];}}if(best)return best;var ces=document.querySelectorAll('[contenteditable="true"]');best=null;bestY=-1;for(var m=0;m<ces.length;m++){if(!BC.visible(ces[m]))continue;var y2=ces[m].getBoundingClientRect().top;if(y2>bestY){bestY=y2;best=ces[m];}}return best;},isLogin:function(){var p=(location.pathname||'').toLowerCase();if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('sign-in')>=0||p.indexOf('/auth')>=0)return true;if(document.querySelector('input[type="password"]'))return true;var nodes=document.querySelectorAll('a,button');for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;},text:function(el){if(!el)return '';return (el.value!==undefined&&el.value!==null)?el.value:(el.textContent||'');},sendState:function(comp){function visAny(b){if(!b)return false;var r=b.getBoundingClientRect();if(r.width<=0||r.height<=0)return false;var st=window.getComputedStyle(b);return st.display!=='none'&&st.visibility!=='hidden';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<6&&c;i++){scopes.push(c);c=c.parentElement;}}else scopes.push(document);var disabled=false;for(var s=0;s<scopes.length;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled||!visAny(btns[j]))continue;if(!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true')return 'enabled';disabled=true;}}return disabled?'disabled':'missing';},report:function(o){try{MuseApkBroadcast.onEvent(JSON.stringify(o));}catch(e){}}};(function(){var out={step:'send',ok:false,via:null,clicked:false};try{var allowClick=__ALLOW_CLICK__;var needle=__NEEDLE__;var clickedBefore=__CLICKED_BEFORE__;var comp=BC.composer();function norm(x){return (x||'').replace(/\s+/g,' ').trim();}if(clickedBefore&&(!comp||norm(BC.text(comp)).indexOf(norm(needle))<0)){out.ok=true;out.via='already';BC.report(out);return;}function vis(b){return BC.visible(b)&&!b.disabled&&b.getAttribute('aria-disabled')!=='true';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<5&&c;i++){scopes.push(c);c=c.parentElement;}}scopes.push(document);var btn=null,disabledSeen=false;for(var s=0;s<scopes.length&&!btn;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled)continue;if(vis(btns[j])){btn=btns[j];break;}if(comp&&s<scopes.length-1&&BC.visible(btns[j])){disabledSeen=true;}}}if(btn&&allowClick){btn.click();out.ok=true;out.clicked=true;out.via='button';BC.report(out);return;}if(btn){out.reason='stillready';BC.report(out);return;}if(disabledSeen){out.reason='notready';BC.report(out);return;}if(comp&&allowClick){comp.focus();var opts={key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true};comp.dispatchEvent(new KeyboardEvent('keydown',opts));comp.dispatchEvent(new KeyboardEvent('keypress',opts));comp.dispatchEvent(new KeyboardEvent('keyup',opts));out.ok=true;out.clicked=true;out.via='enter';}else if(comp){out.reason='stillready';}else{out.reason='nocomposer';}}catch(e){out.reason='error';out.err=''+e;}BC.report(out);})()"""
        private const val BC_VERIFY_JS = """var BC={visible:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';},composer:function(){var sels=['textarea[data-testid*="composer" i]','textarea[placeholder*="pesan" i]','textarea[placeholder*="message" i]','textarea[placeholder*="tulis" i]','textarea[placeholder*="tanya" i]','textarea[placeholder*="ask" i]','textarea[aria-label*="pesan" i]','textarea[aria-label*="message" i]','[contenteditable="true"][data-testid*="composer" i]','[contenteditable="true"][role="textbox"]','[contenteditable="true"][aria-label*="pesan" i]','[contenteditable="true"][aria-label*="message" i]'];for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);for(var j=0;j<els.length;j++){if(BC.visible(els[j]))return els[j];}}var tas=document.querySelectorAll('textarea'),best=null,bestY=-1;for(var k=0;k<tas.length;k++){if(!BC.visible(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;if(y>bestY){bestY=y;best=tas[k];}}if(best)return best;var ces=document.querySelectorAll('[contenteditable="true"]');best=null;bestY=-1;for(var m=0;m<ces.length;m++){if(!BC.visible(ces[m]))continue;var y2=ces[m].getBoundingClientRect().top;if(y2>bestY){bestY=y2;best=ces[m];}}return best;},isLogin:function(){var p=(location.pathname||'').toLowerCase();if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('sign-in')>=0||p.indexOf('/auth')>=0)return true;if(document.querySelector('input[type="password"]'))return true;var nodes=document.querySelectorAll('a,button');for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;},text:function(el){if(!el)return '';return (el.value!==undefined&&el.value!==null)?el.value:(el.textContent||'');},sendState:function(comp){function visAny(b){if(!b)return false;var r=b.getBoundingClientRect();if(r.width<=0||r.height<=0)return false;var st=window.getComputedStyle(b);return st.display!=='none'&&st.visibility!=='hidden';}function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);var c=comp.parentElement;for(var i=0;i<6&&c;i++){scopes.push(c);c=c.parentElement;}}else scopes.push(document);var disabled=false;for(var s=0;s<scopes.length;s++){var btns=scopes[s].querySelectorAll('button,[role="button"],input[type="submit"]');for(var j=0;j<btns.length;j++){var l=lab(btns[j]);var labelled=(l.indexOf('send')>=0||l.indexOf('kirim')>=0)||btns[j].getAttribute('type')==='submit';if(!labelled||!visAny(btns[j]))continue;if(!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true')return 'enabled';disabled=true;}}return disabled?'disabled':'missing';},report:function(o){try{MuseApkBroadcast.onEvent(JSON.stringify(o));}catch(e){}}};(function(){var out={step:'verify',found:false,composerPresent:false,composerClear:false,composerTextGone:false,sendState:'missing',isLogin:false,url:location.href};try{var needle=__NEEDLE__;var clickedBefore=__CLICKED_BEFORE__;out.clickedBefore=!!clickedBefore;function norm(x){return (x||'').replace(/\s+/g,' ').trim().toLowerCase();}var comp=BC.composer();var ct=comp?BC.text(comp):'';var nNeedle=norm(needle);out.composerPresent=!!comp;out.composerClear=!!comp&&norm(ct)==='';out.composerTextGone=!!comp&&(nNeedle===''||norm(ct).indexOf(nNeedle)<0);out.sendState=BC.sendState(comp);out.isLogin=BC.isLogin();if(nNeedle&&document.body){var parts=[];var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);var n;while(n=walker.nextNode()){if(comp&&(n.parentNode===comp||comp.contains(n)))continue;if(n.nodeValue)parts.push(n.nodeValue);}var hay=norm(parts.join(' '));var probes=[nNeedle,nNeedle.substring(0,80),nNeedle.substring(0,48)];for(var i=0;i<probes.length;i++){if(probes[i]&&hay.indexOf(probes[i])>=0){out.found=true;break;}}}}catch(e){out.err=''+e;}BC.report(out);})()"""
        private const val BLOB_HOOK_JS = """(function(){try{if(window.__museapkBlobHook){return;}window.__museapkBlobHook=true;window.__museapkBlobStash={};window.__museapkBlobOrder=[];var orig=URL.createObjectURL.bind(URL);URL.createObjectURL=function(obj){var u=orig(obj);try{if(obj instanceof Blob){var stash=window.__museapkBlobStash;var order=window.__museapkBlobOrder;stash[u]=obj;order.push(u);while(order.length>6){var old=order.shift();if(old!==u){delete stash[old];}}}}catch(e){}return u;};}catch(e){}})()"""
        private const val PROBE_JS = """(function(){var out={avatar:null,score:0};try{var imgs=document.querySelectorAll('img');var best=null;var excl=['logo','mascot','jolly','brand'];for(var i=0;i<imgs.length;i++){var im=imgs[i];var src=im.currentSrc||im.src||'';if(!src)continue;if(src.indexOf('data:')===0&&src.length>400000)continue;var r=im.getBoundingClientRect();if(r.width<16||r.height<16||r.width>110||r.height>110)continue;var ratio=r.width/r.height;if(ratio<0.7||ratio>1.43)continue;var hint=(src.length>300?src.substring(0,300):src);hint=(' '+hint+' '+(im.alt||'')+' '+((typeof im.className==='string')?im.className:'')).toLowerCase();var bad=false;for(var e=0;e<excl.length;e++){if(hint.indexOf(excl[e])>=0){bad=true;break;}}if(bad)continue;var clickable=!!(im.closest&&im.closest('button,a,[role="button"]'));var inHeader=!!(im.closest&&im.closest('header,nav'));var topRight=r.top<140&&r.left>window.innerWidth*0.5;var sc=0;if(topRight&&clickable)sc+=10;else if(topRight)sc+=4;if(hint.indexOf('avatar')>=0)sc+=5;if(hint.indexOf('profile')>=0)sc+=4;if(inHeader)sc+=2;if(clickable)sc+=1;if(sc>0&&(!best||sc>best.sc))best={u:src,sc:sc};}if(best){out.avatar=best.u;out.score=best.sc;}}catch(e){}try{MuseApkBridge.onProbe(JSON.stringify(out));}catch(e){}})()"""
        private const val USAGE_NAV_JS = """(function(){var TICK=__TICK__;var W=window.innerWidth||0,H=window.innerHeight||0;function bodyText(){try{return document.body?(document.body.innerText||''):'';}catch(e){return '';}}var t=bodyText();var low=t.toLowerCase();var D={len:t.length,fS:t.indexOf('Settings')>=0?1:0,fG:t.indexOf('General')>=0?1:0,fU:t.indexOf('Usage')>=0?1:0,fP:t.indexOf('plan')>=0?1:0,fPct:t.indexOf('% used')>=0?1:0,tick:TICK};function ret(o){for(var k in D){o[k]=D[k];}return JSON.stringify(o);}function vis(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<8||r.height<8)return false;var st=window.getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';}function clean(s,n){return (s||'').replace(/\s+/g,' ').trim().substring(0,n);}if(TICK===1){var sv=[];var sels=document.querySelectorAll('button,a,[role="button"]');for(var si=0;si<sels.length&&sv.length<80;si++){var se=sels[si];if(!vis(se))continue;var sr=se.getBoundingClientRect();sv.push('label=<'+clean(se.getAttribute('aria-label')||se.getAttribute('title')||'',40)+'> text=<'+clean(se.innerText||se.textContent||'',30)+'> rect=<'+Math.round(sr.left)+','+Math.round(sr.top)+','+Math.round(sr.width)+','+Math.round(sr.height)+'>');}D.survey=sv;}var hasU=low.indexOf('usage')>=0&&(low.indexOf(' plan')>=0||low.indexOf('weekly limit resets on')>=0||low.indexOf('additional tokens')>=0||low.indexOf('% used')>=0);if(hasU){return ret({state:'found',url:location.href,text:t.substring(0,24000)});}function clickEl(el){var target=el;for(var up=0;up<5&&target;up++){var tag=target.tagName;if(tag==='BUTTON'||tag==='A'||target.getAttribute('role')==='button'||target.getAttribute('role')==='menuitem')break;target=target.parentElement;}try{(target||el).click();}catch(e){try{el.click();}catch(e2){}}}function clickRow(word){var els=document.querySelectorAll('a,button,[role="button"],[role="menuitem"],[role="tab"],[role="link"],li,div,span');var best=null,bestArea=1e18;for(var i=0;i<els.length;i++){var el=els[i];if(!vis(el))continue;var s=(el.textContent||'').trim().toLowerCase();if(s!==word)continue;var r=el.getBoundingClientRect();var area=r.width*r.height;if(area<bestArea){bestArea=area;best=el;}}if(!best)return false;clickEl(best);return true;}function findDialog(){var ds=document.querySelectorAll('[role="dialog"],[role="alertdialog"],dialog[open]');for(var i=0;i<ds.length;i++){if(vis(ds[i]))return ds[i];}var all=document.querySelectorAll('div,section,aside');var best=null;for(var j=0;j<all.length;j++){var el=all[j];if(!vis(el))continue;if(window.getComputedStyle(el).position!=='fixed')continue;var r=el.getBoundingClientRect();if(r.width>=W*0.5&&r.height>=H*0.25&&(r.width*r.height)<(W*H)*0.98&&(el.textContent||'').trim().length>0)best=el;}return best;}function dialogHeading(dlg){var hs=dlg.querySelectorAll('h1,h2,h3,[role="heading"]');for(var i=0;i<hs.length;i++){var h=clean(hs[i].textContent||'',30);if(h)return h;}return clean((dlg.innerText||'').split('\n')[0]||'',30);}function dismissDialog(dlg,hd){var cs=dlg.querySelectorAll('button,a,[role="button"]');for(var i=0;i<cs.length;i++){var c=cs[i];if(!vis(c))continue;var lab=(c.getAttribute('aria-label')||'')+' '+(c.getAttribute('title')||'');var txt=(c.textContent||'').trim();if(/close|tutup/i.test(lab)||txt==='×'||txt==='✕'||txt==='✖'){window.__mmEsc=null;clickEl(c);return 'closebtn';}}if(window.__mmEsc!==hd){window.__mmEsc=hd;try{var ev=new KeyboardEvent('keydown',{key:'Escape',code:'Escape',keyCode:27,which:27,bubbles:true,cancelable:true});document.dispatchEvent(ev);window.dispatchEvent(ev);}catch(e){}return 'escape';}var dr=dlg.getBoundingClientRect();var px,py;if(dr.left<=4){px=Math.round(W*0.95);py=Math.round(H*0.50);}else if(dr.bottom>=H-4){px=Math.round(W*0.50);py=Math.round(H*0.04);}else if(dr.right>=W-4){px=Math.round(W*0.05);py=Math.round(H*0.50);}else{px=Math.round(W*0.50);py=Math.round(H*0.04);}var pt=null;try{pt=document.elementFromPoint(px,py);}catch(e){}if(pt){try{pt.click();}catch(e){}}window.__mmEsc=null;return 'scrim';}var hasAnchor=t.indexOf('Settings')>=0||t.indexOf('General')>=0||t.indexOf('Usage')>=0;if(!hasAnchor){var dlg=findDialog();if(dlg){var hd=dialogHeading(dlg);var dm=dismissDialog(dlg,hd);return ret({state:'acted',what:'closedialog',dlg:hd,dm:dm,url:location.href});}}if(clickRow('general')){return ret({state:'acted',what:'general',url:location.href});}if(clickRow('settings')){return ret({state:'acted',what:'settings',url:location.href});}function menuByBottomNav(){var els=document.querySelectorAll('button,a,[role="button"],[role="tab"],div,span');var cands=[];for(var i=0;i<els.length;i++){var el=els[i];if(!vis(el))continue;var r=el.getBoundingClientRect();if(r.bottom<H*0.90)continue;if(r.width>W*0.22||r.height>H*0.10)continue;cands.push({el:el,r:r});}if(!cands.length)return null;var maxB=-1;for(var j=0;j<cands.length;j++){if(cands[j].r.bottom>maxB)maxB=cands[j].r.bottom;}var best=null,bestLeft=-1,bestW=-1;for(var k=0;k<cands.length;k++){var c=cands[k];if(c.r.bottom<maxB-16)continue;if(c.r.left>bestLeft||(c.r.left===bestLeft&&c.r.width>bestW)){best=c;bestLeft=c.r.left;bestW=c.r.width;}}if(!best)return null;var d='label=<'+clean(best.el.getAttribute('aria-label')||best.el.getAttribute('title')||'',40)+'> text=<'+clean(best.el.innerText||best.el.textContent||'',30)+'> rect=<'+Math.round(best.r.left)+','+Math.round(best.r.top)+','+Math.round(best.r.width)+','+Math.round(best.r.height)+'>';clickEl(best.el);return d;}function menuByLabel(){var els=document.querySelectorAll('button,a,[role="button"]');for(var i=0;i<els.length;i++){var el=els[i];if(!vis(el))continue;var lab=(el.getAttribute('aria-label')||'')+' '+(el.getAttribute('title')||'');if(/menu|tabs|navigasi|navigation/i.test(lab)){clickEl(el);return true;}}return false;}function menuByHeader(){var els=document.querySelectorAll('button,[role="button"]');var best=null,bestLeft=1e18;for(var i=0;i<els.length;i++){var el=els[i];if(!vis(el))continue;var r=el.getBoundingClientRect();if(r.top<H*0.15&&r.left<bestLeft){bestLeft=r.left;best=el;}}if(best){clickEl(best);return true;}return false;}function menuByZone(){var els=document.querySelectorAll('button,[role="button"]');var cands=[];for(var j=0;j<els.length;j++){var b=els[j];if(!vis(b))continue;var rb=b.getBoundingClientRect();if(rb.bottom>H*0.70&&rb.left<W*0.35){cands.push({el:b,left:rb.left});}}cands.sort(function(x,y){return x.left-y.left;});if(cands.length){var idx=TICK%cands.length;clickEl(cands[idx].el);return idx;}return -1;}var bn=menuByBottomNav();if(bn){return ret({state:'acted',what:'menubottomnav',mel:bn,url:location.href});}if(menuByLabel()){return ret({state:'acted',what:'menulabel',url:location.href});}if(menuByHeader()){return ret({state:'acted',what:'menuheader',url:location.href});}var zi=menuByZone();if(zi>=0){return ret({state:'acted',what:'menuzone'+zi,url:location.href});}return ret({state:'idle',url:location.href});})()"""

        private var sSuffixConfigured = false

        @JvmStatic
        fun requestCloseSlot(context: Context, slot: Int) {
            val intent = Intent(ACTION_CLOSE_SLOT)
            intent.putExtra(EXTRA_CLOSE_SLOT, slot)
            intent.setPackage(context.packageName)
            context.sendBroadcast(intent)
        }

        fun writeBytesToDownloads(
            context: Context,
            name: String,
            mimeType: String?,
            bytes: ByteArray,
        ): Boolean {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put("_display_name", name)
                        if (!mimeType.isNullOrEmpty()) put("mime_type", mimeType)
                        put("relative_path", Environment.DIRECTORY_DOWNLOADS)
                        put("is_pending", 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values,
                    ) ?: return false
                    var ok = true
                    val output = context.contentResolver.openOutputStream(uri)
                    if (output == null) {
                        ok = false
                    } else {
                        output.use { it.write(bytes) }
                    }
                    val done = ContentValues().apply { put("is_pending", 0) }
                    context.contentResolver.update(uri, done, null, null)
                    if (!ok) context.contentResolver.delete(uri, null, null)
                    ok
                } else {
                    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?: return false
                    if (!dir.exists()) dir.mkdirs()
                    FileOutputStream(uniqueDownloadFile(dir, name)).use { it.write(bytes) }
                    true
                }
            } catch (e: Exception) {
                false
            }
        }

        private fun uniqueDownloadFile(dir: File, name: String): File {
            val target = File(dir, name)
            if (!target.exists()) return target
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0) name.substring(0, dot) else name
            val ext = if (dot > 0) name.substring(dot) else ""
            for (i in 1 until 100) {
                val candidate = File(dir, "$base ($i)$ext")
                if (!candidate.exists()) return candidate
            }
            return File(dir, name)
        }
    }

    protected abstract fun accountNumber(): Int

    private var accForeground = false
    private var accLastNotifyAt = 0L
    private var bcActive = false
    private var bcBackground = false
    private var bcDetectAttempts = 0
    private var bcFinished = false
    private var bcInsertAttempts = 0
    private var bcJobId = 0L
    private var bcLastSendClickAt = 0L
    private var bcMessage: String? = null
    private var bcOverlay: View? = null
    private var bcProgressText: TextView? = null
    private var bcSendAttempts = 0
    private var bcSendClicks = 0
    private var bcStartUrl: String? = null
    private var bcVerifyAttempts = 0
    private var bcVerifyClearStreak = 0
    private var bcVerifyFoundStreak = 0
    private var bcVerifySettledStreak = 0
    private var bestAvatarScore = 0
    private var bestAvatarUrl: String? = null
    private var closeReceiverRegistered = false
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var mainPausedForSync = false
    private var mainSavedState: Bundle? = null
    private var mainStarted = false
    private var pendingPermissionRequest: PermissionRequest? = null
    private var popupWebView: WebView? = null
    private var probeFailReason: String? = null
    private var probeLastResult: UsageParser.Result? = null
    private var probeLastText: String? = null
    private var probeLogBuf: StringBuilder? = null
    private var resetLaunch = false
    private var root: FrameLayout? = null
    private var syncOverlay: View? = null
    private var usageForced = false
    private var usageNavTicks = 0
    private var usageReturn = false
    private var usageRunning = false
    private var usageSkipped = false
    private var usageStarted = false
    private var usageTicking = false
    private var usageView: WebView? = null
    private var webView: WebView? = null

    private val bcHandler = Handler(Looper.getMainLooper())
    private var bcPhase = BC_PHASE_IDLE
    private var bcLastSendReason = ""

    private val blobTransfers = ConcurrentHashMap<String, BlobTransfer>()
    private val recentSavedDownloads = ConcurrentHashMap<String, Long>()

    private val bcOverlayTick = object : Runnable {
        override fun run() {
            if (bcOverlay == null) return
            val progress = BroadcastStore.readProgress(this@BaseAccountActivity, bcJobId)
            if (progress != null) {
                bcProgressText?.text =
                    Lang.tr(this@BaseAccountActivity, "${progress[0]} dari ${progress[1]} terkirim")
            }
            if (accForeground) {
                BroadcastStore.writePresence(this@BaseAccountActivity, bcJobId)
            }
            bcHandler.postDelayed(this, 500L)
        }
    }

    private val bcTimeoutRunnable = Runnable {
        bcFail(
            if (bcPhase == BC_PHASE_SEND || bcPhase == BC_PHASE_VERIFY) {
                "timeout sesudah kirim, tidak diulang agar tidak dobel"
            } else {
                "timeout sebelum kirim"
            },
        )
    }

    private val bcDetectTick = object : Runnable {
        override fun run() {
            if (!bcActive || bcFinished || bcPhase != BC_PHASE_DETECT) return
            bcDetectAttempts++
            if (bcDetectAttempts > BC_DETECT_MAX_ATTEMPTS) {
                bcFail("halaman/composer tidak siap")
            } else {
                evalBc(BC_DETECT_JS)
                bcHandler.postDelayed(this, 900L)
            }
        }
    }

    private val bcSendTick = object : Runnable {
        override fun run() {
            if (!bcActive || bcFinished || bcPhase != BC_PHASE_SEND) return
            bcSendAttempts++
            if (bcSendAttempts <= BC_SEND_MAX_ATTEMPTS) {
                evalBc(bcSendJs())
                bcHandler.postDelayed(this, BC_SEND_POLL_MS)
            } else {
                bcFail(bcLastSendReason.ifEmpty { "tombol kirim tidak aktif" })
            }
        }
    }

    private val bcVerifyTick = object : Runnable {
        override fun run() {
            if (!bcActive || bcFinished || bcPhase != BC_PHASE_VERIFY) return
            bcVerifyAttempts++
            if (bcVerifyAttempts > BC_VERIFY_MAX_ATTEMPTS) {
                bcFail("terkirim belum terverifikasi, tidak diulang agar tidak dobel")
            } else {
                evalBc(bcVerifyJs())
                bcHandler.postDelayed(this, BC_VERIFY_POLL_MS)
            }
        }
    }

    private val warmTick = object : Runnable {
        override fun run() {
            SlotStore.touchWarm(this@BaseAccountActivity, accountNumber())
            bcHandler.postDelayed(this, WARM_HEARTBEAT_MS)
        }
    }

    private val accWatchTick = object : Runnable {
        override fun run() {
            accWatchProbe(false)
            bcHandler.postDelayed(this, if (accForeground) 60_000L else 90_000L)
        }
    }

    private val usageTimeoutRunnable = Runnable {
        probeFailReason = "timeout (60s habis)"
        finishUsageProbe(false)
    }

    private val usageNavTick = object : Runnable {
        override fun run() {
            val view = usageView
            if (!usageRunning || view == null) {
                usageTicking = false
                return
            }
            usageNavTicks++
            if (usageNavTicks > USAGE_NAV_MAX_TICKS) {
                probeFailReason = "batas langkah (25 poll) tercapai"
                finishUsageProbe(false)
                return
            }
            bcHandler.postDelayed(this, USAGE_NAV_INTERVAL_MS)
        try {
            val js = USAGE_NAV_JS.replace("__TICK__", usageNavTicks.toString())
            view.evaluateJavascript(js) { value -> onUsageNavResult(value) }
        } catch (e: Exception) {
        }
        }
    }

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val slot = intent.getIntExtra(EXTRA_CLOSE_SLOT, -1)
            if (intent.action == ACTION_BROADCAST_RUN) {
                if (slot == accountNumber() && webView != null && !isFinishing) {
                    val jobId = intent.getLongExtra(EXTRA_BROADCAST_JOB, 0L)
                    if (BroadcastService.isActiveJob(context, jobId)) {
                        if (!bcActive || bcFinished) {
                            bcBackground = true
                            bcJobId = jobId
                            showBcOverlay()
                        }
                        BroadcastStore.writeAck(context, jobId, accountNumber())
                    }
                }
                return
            }
            if (slot == 0 || slot == accountNumber()) {
                finish()
            }
        }
    }

    override fun attachBaseContext(context: Context) {
        super.attachBaseContext(AppTheme.pinnedContext(context))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reset = intent.getBooleanExtra(EXTRA_RESET, false)
        bcBackground = intent.getBooleanExtra(EXTRA_BROADCAST_HIDDEN, false)
        if (bcBackground) {
            overridePendingTransition(0, 0)
            bcJobId = intent.getLongExtra(EXTRA_BROADCAST_JOB, 0L)
        }
        if (!sSuffixConfigured) {
            WebView.setDataDirectorySuffix("acc" + accountNumber())
            sSuffixConfigured = true
            if (reset) {
                wipeDataDirectory()
                SlotStore.clear(this, accountNumber())
            }
        }
        if (!bcBackground) {
            SlotStore.markOpened(this, accountNumber())
        }
        if (savedInstanceState == null && !reset && !bcBackground) {
            SlotStore.recordOpen(this, accountNumber())
        }
        SlotStore.markWarmStart(this, accountNumber())
        bcHandler.postDelayed(warmTick, WARM_HEARTBEAT_MS)
        bcHandler.postDelayed(accWatchTick, 20_000L)
        registerCloseReceiver()
        if (SlotStore.hasAvatar(this, accountNumber())) {
            SlotStore.markHasAccount(this, accountNumber())
        }

        val frame = FrameLayout(this)
        root = frame
        if (bcBackground) {
            window.setBackgroundDrawable(AuroraBackground(AppTheme.of(this), true))
            frame.background = AuroraBackground(AppTheme.of(this), true)
        } else {
            frame.setBackgroundColor(AppTheme.of(this).bg)
        }
        setContentView(frame)
        AppTheme.applyChrome(this)
        AppTheme.applyHighRefresh(window)
        if (bcBackground) {
            showBcOverlay()
        }

        // Proxy per akun diterapkan SEBELUM WebView dibuat (wajib: proxy override
        // hanya berlaku untuk WebView yang dibuat sesudahnya).
        ProxyHelper.applyForSlot(this, accountNumber())
        val main = WebView(this)
        main.setBackgroundColor(AppTheme.of(this).bg)
        frame.addView(main, 0, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        webView = main
        configureWebView(main, false)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(main, true)
        }
        resetLaunch = reset
        mainSavedState = savedInstanceState

        val launchIntent = intent
        val broadcastMessage = launchIntent.getStringExtra(EXTRA_BROADCAST_MESSAGE)
        val hasBroadcastMessage = !broadcastMessage.isNullOrEmpty()
        val probeUsage = launchIntent.getBooleanExtra(EXTRA_PROBE_USAGE, false)
        var startProbe = false
        if (probeUsage) {
            usageForced = true
            usageReturn = launchIntent.getBooleanExtra(EXTRA_PROBE_RETURN, false)
            usageStarted = true
            startProbe = true
        } else if (!reset && !hasBroadcastMessage &&
            (SlotStore.hasAccount(this, accountNumber()) ||
                SlotStore.hasAvatar(this, accountNumber()))
        ) {
            val usage = SlotStore.readUsage(this, accountNumber())
            if (usage == null || System.currentTimeMillis() - usage.at >= USAGE_STALE_MS) {
                usageStarted = true
                startProbe = true
            }
        }
        if (hasBroadcastMessage) {
            usageStarted = true
        }
        if (!probeUsage && !hasBroadcastMessage && !reset) {
            enforceWarmCap()
        }
        if (startProbe) {
            val forced = usageForced
            bcHandler.postDelayed({ startUsageProbe(forced) }, 300L)
        } else {
            startMainWebView()
        }
        startBroadcast(launchIntent)
    }

    private fun showBcOverlay() {
        val frame = root ?: return
        val existing = bcOverlay
        if (existing != null) {
            existing.bringToFront()
            return
        }
        val theme = AppTheme.of(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = AuroraBackground(theme, true)
            isClickable = true
            isFocusable = true
        }
        val mark = LoadingMark(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        column.addView(mark)
        val title = TextView(this).apply {
            text = Lang.tr(this@BaseAccountActivity, "Mengirim…")
            setTextColor(theme.textPrimary)
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(22)
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        column.addView(title)
        val progressText = TextView(this).apply {
            setTextColor(theme.textMuted)
            textSize = 14.5f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(BC_INSERT_MAX_ATTEMPTS)
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        bcProgressText = progressText
        column.addView(progressText)
        val progress = BroadcastStore.readProgress(this, bcJobId)
        if (progress != null) {
            progressText.text =
                Lang.tr(this, "${progress[0]} dari ${progress[1]} terkirim")
        }
        frame.addView(column, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        bcOverlay = column
        bcHandler.removeCallbacks(bcOverlayTick)
        bcHandler.post(bcOverlayTick)
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { it.setExcludeFromRecents(true) }
        } catch (e: Exception) {
        }
    }

    private fun hideBcOverlay() {
        bcHandler.removeCallbacks(bcOverlayTick)
        val overlay = bcOverlay
        if (overlay != null && root != null) {
            root?.removeView(overlay)
        }
        bcOverlay = null
        bcProgressText = null
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { it.setExcludeFromRecents(false) }
        } catch (e: Exception) {
        }
    }

    private fun startMainWebView() {
        val main = webView ?: return
        if (mainStarted) return
        mainStarted = true
        if (resetLaunch) {
            clearWebStorage()
            main.loadUrl(HOME_URL)
        } else if (mainSavedState == null) {
            main.loadUrl(HOME_URL)
        } else {
            main.restoreState(mainSavedState!!)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val reset = intent.getBooleanExtra(EXTRA_RESET, false)
        val hasBroadcastMessage = intent.hasExtra(EXTRA_BROADCAST_MESSAGE)
        val probeUsage = intent.getBooleanExtra(EXTRA_PROBE_USAGE, false)
        if (!reset && !hasBroadcastMessage && !probeUsage) {
            SlotStore.markOpened(this, accountNumber())
            SlotStore.recordOpen(this, accountNumber())
        }
        if (reset && webView != null) {
            mainStarted = true
            clearWebStorage()
            webView?.loadUrl(HOME_URL)
        }
        if (hasBroadcastMessage && webView != null) {
            bcBackground = intent.getBooleanExtra(EXTRA_BROADCAST_HIDDEN, false)
            if (bcBackground) {
                bcJobId = intent.getLongExtra(EXTRA_BROADCAST_JOB, 0L)
                showBcOverlay()
                overridePendingTransition(0, 0)
            }
            webView?.loadUrl(HOME_URL)
            startBroadcast(intent)
        } else {
            bcBackground = false
            hideBcOverlay()
        }
        if (probeUsage) {
            usageForced = true
            usageReturn = intent.getBooleanExtra(EXTRA_PROBE_RETURN, false)
            usageStarted = true
            startUsageProbe(true)
        }
    }

    private fun registerCloseReceiver() {
        if (closeReceiverRegistered) return
        val filter = IntentFilter(ACTION_CLOSE_SLOT).apply {
            addAction(ACTION_BROADCAST_RUN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(closeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(closeReceiver, filter)
        }
        closeReceiverRegistered = true
    }

    private fun enforceWarmCap() {
        val warmSlots = SlotStore.warmSlots(this, SLOT_TOTAL)
        val excess = warmSlots.size - WARM_CAP
        if (excess <= 0) return
        val others = warmSlots
            .filter { it != accountNumber() }
            .sortedBy { SlotStore.warmSince(this, it) }
        for (i in 0 until min(excess, others.size)) {
            requestCloseSlot(this, others[i])
        }
    }

    private fun configureWebView(view: WebView, isPopup: Boolean) {
        view.settings.apply {
            javaScriptEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            builtInZoomControls = false
            userAgentString = USER_AGENT
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            if (!isPopup) {
                offscreenPreRaster = true
            }
        }
        view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        setRendererPriority(view, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            try {
                view.setRequestedFrameRate(-4.0f)
            } catch (e: Exception) {
            }
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        view.addJavascriptInterface(AvatarBridge(this), "MuseApkBridge")
        view.addJavascriptInterface(BroadcastBridge(this), "MuseApkBroadcast")
        view.addJavascriptInterface(BlobBridge(this), "MuseApkBlob")
        view.webViewClient = AccountWebViewClient()
        view.webChromeClient = AccountChromeClient(isPopup)
        view.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            onDownloadStart(view, url, userAgent, contentDisposition, mimeType, contentLength)
        }
    }

    private fun setRendererPriority(view: WebView?, high: Boolean) {
        if (view == null) return
        val policy = if (high) {
            WebView.RENDERER_PRIORITY_IMPORTANT
        } else {
            WebView.RENDERER_PRIORITY_WAIVED
        }
        try {
            view.setRendererPriorityPolicy(policy, true)
        } catch (e: Exception) {
        }
    }

    private inner class AccountWebViewClient : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            return handleUrl(request.url)
        }

        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            return handleUrl(Uri.parse(url))
        }

        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            injectBlobHook(view)
            if (url != null && url.contains("muse.ai")) {
                checkSessionCookie()
                runProbe(view)
                if (!SlotStore.hasAvatar(this@BaseAccountActivity, accountNumber())) {
                    view.postDelayed({ runProbe(view) }, 2_500L)
                }
                maybeStartUsageProbe()
                if (view == webView) {
                    view.postDelayed({ accWatchProbe(false) }, 4_000L)
                }
            }
        }
    }

    private inner class AccountChromeClient(private val isPopup: Boolean) : WebChromeClient() {
        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message,
        ): Boolean {
            if (isPopup || popupWebView != null) return false
            val popup = WebView(this@BaseAccountActivity)
            popup.setBackgroundColor(AppTheme.of(this@BaseAccountActivity).bg)
            root?.addView(popup, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ))
            configureWebView(popup, true)
            popupWebView = popup
            (resultMsg.obj as WebView.WebViewTransport).webView = popup
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(view: WebView) {
            if (view == popupWebView) {
                closePopup()
            }
        }

        override fun onShowFileChooser(
            view: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams,
        ): Boolean {
            fileCallback?.onReceiveValue(null)
            fileCallback = filePathCallback
            return try {
                startActivityForResult(fileChooserParams.createIntent(), REQ_FILE_CHOOSER)
                true
            } catch (e: ActivityNotFoundException) {
                fileCallback = null
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            handlePermissionRequest(request)
        }
    }

    private fun closePopup() {
        val popup = popupWebView ?: return
        root?.removeView(popup)
        popup.destroy()
        popupWebView = null
    }

    private class BlobTransfer(
        val fileName: String,
        val mimeType: String,
        val total: Long,
        val temp: File,
        val out: FileOutputStream,
        val logUrl: String,
    ) {
        var chunks: Int = 0
        var dead: Boolean = false
        var written: Long = 0L
    }

    private fun noteDownloadSaved(name: String) {
        if (name.isNotEmpty()) {
            recentSavedDownloads[name] = System.currentTimeMillis()
        }
    }

    private fun savedRecently(name: String?): Boolean {
        if (name == null) return false
        val at = recentSavedDownloads[name] ?: return false
        return System.currentTimeMillis() - at <= SAVED_SUPPRESS_WINDOW_MS
    }

    private fun failureHasil(duplicate: Boolean, cause: String): String {
        return if (duplicate) {
            "DIABAIKAN — duplikat, berkas bernama sama sudah tersimpan barusan; " +
                "sebab percobaan ini: $cause"
        } else {
            "GAGAL — $cause"
        }
    }

    private fun injectBlobHook(view: WebView) {
        try {
            view.evaluateJavascript(BLOB_HOOK_JS, null)
        } catch (e: Exception) {
        }
    }

    private fun onDownloadStart(
        view: WebView,
        url: String?,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ) {
        when {
            url != null && url.startsWith("blob:") -> {
                startBlobDownload(view, url, contentDisposition, mimeType)
            }
            url != null && url.startsWith("data:") -> {
                startDataDownload(url, contentDisposition, mimeType)
            }
            url == null || (!url.startsWith("http://") && !url.startsWith("https://")) -> {
                val log = buildString {
                    append("Jalur: tidak dikenal\n")
                    append("URL: ").append(DownloadLog.urlForLog(url)).append('\n')
                    append("Berkas: ")
                        .append(if (url == null) "unduhan" else sanitizeFileName(
                            URLUtil.guessFileName(url, contentDisposition, mimeType),
                        ))
                        .append(" · MIME: ")
                        .append(if (mimeType.isNullOrEmpty()) "-" else mimeType)
                        .append('\n')
                    append("Hasil: GAGAL — skema URL tidak didukung untuk unduhan")
                }
                DownloadLog.record(this, accountNumber(), log)
                Toast.makeText(this, Lang.tr(this, "Unduhan gagal dimulai"),
                    Toast.LENGTH_SHORT).show()
            }
            else -> {
                startHttpDownload(view, url, userAgent, contentDisposition, mimeType, contentLength)
            }
        }
    }

    private fun startHttpDownload(
        view: WebView?,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ) {
        val referer = view?.url
        val ua = if (userAgent.isNullOrEmpty()) USER_AGENT else userAgent
        val name = sanitizeFileName(URLUtil.guessFileName(url, contentDisposition, mimeType))
        toastOnMain("Mengunduh $name")
        Thread(
            { runHttpDownload(url, name, mimeType, contentLength, ua, referer) },
            "http-download",
        ).start()
    }

    /**
     * Unduhan http di thread latar: mengikuti redirect (maks 10), mengirim
     * User-Agent + cookie WebView + Referer halaman, menyimpan ke berkas
     * sementara lalu memindahkannya ke folder Unduhan. Hasilnya selalu
     * dicatat ke DownloadLog dengan format yang sama di semua jalur unduhan.
     */
    private fun runHttpDownload(
        url: String,
        fileName: String,
        mimeType: String?,
        reportedLength: Long,
        userAgent: String,
        referer: String?,
    ) {
        val logUrl = DownloadLog.urlForLog(url)
        var mime = mimeType ?: ""
        var name = fileName
        var redirects = 0
        var responseCode = -1
        var written = 0L
        var reported = reportedLength
        var error: String? = null
        var currentUrl = url
        var tempFile: File? = null
        try {
            tempFile = File.createTempFile("httpdl-", ".part", cacheDir)
            var conn: HttpURLConnection? = null
            try {
                while (true) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 30_000
                        readTimeout = 60_000
                        setRequestProperty("User-Agent", userAgent)
                        CookieManager.getInstance().getCookie(currentUrl)
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { setRequestProperty("Cookie", it) }
                        if (redirects == 0 && !referer.isNullOrEmpty()) {
                            setRequestProperty("Referer", referer)
                        }
                    }
                    responseCode = conn.responseCode
                    if (responseCode == 301 || responseCode == 302 ||
                        responseCode == 303 || responseCode == 307 || responseCode == 308
                    ) {
                        val location = conn.getHeaderField("Location")
                        conn.disconnect()
                        conn = null
                        if (location.isNullOrEmpty()) {
                            error = "HTTP $responseCode tanpa Location"
                            break
                        }
                        redirects++
                        if (redirects > SLOT_TOTAL) {
                            error = "terlalu banyak redirect (>10)"
                            break
                        }
                        currentUrl = URL(URL(currentUrl), location).toString()
                        continue
                    }
                    break
                }
                if (error == null) {
                    if (conn == null) {
                        error = "koneksi tidak terbentuk"
                    } else if (responseCode < 200 || responseCode >= 300) {
                        error = "HTTP $responseCode"
                    } else {
                        conn.getHeaderField("Content-Disposition")
                            ?.takeIf { it.isNotEmpty() }
                            ?.let {
                                name = sanitizeFileName(
                                    URLUtil.guessFileName(currentUrl, it, mime),
                                )
                            }
                        conn.contentType?.let { contentType ->
                            val semi = contentType.indexOf(';')
                            val clean = (if (semi >= 0) contentType.substring(0, semi)
                            else contentType).trim()
                            if (clean.isNotEmpty()) mime = clean
                        }
                        val length = conn.contentLengthLong
                        if (length >= 0) reported = length
                        conn.inputStream.use { input ->
                            FileOutputStream(tempFile).use { out ->
                                val buffer = ByteArray(65_536)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    out.write(buffer, 0, read)
                                    written += read
                                }
                            }
                        }
                        val moveError = moveFileToDownloads(tempFile, name, mime)
                        if (moveError != null) {
                            error = "gagal menyimpan: $moveError"
                        }
                    }
                }
            } catch (e: Exception) {
                error = e.javaClass.simpleName +
                    (e.message?.let { ": $it" } ?: "")
            } finally {
                conn?.disconnect()
            }
        } catch (e: Exception) {
            error = e.javaClass.simpleName +
                (e.message?.let { ": $it" } ?: "")
        }

        val duplicate = error != null && savedRecently(name)
        if (error == null) {
            noteDownloadSaved(name)
        }
        val log = buildString {
            append("Jalur: native-http\n")
            append("URL: ").append(logUrl).append('\n')
            append("Berkas: ").append(name).append(" · MIME: ")
                .append(if (mime.isEmpty()) "-" else mime)
                .append(" · Panjang dilaporkan: ").append(DownloadLog.bytes(reported))
                .append('\n')
            if (error == null) {
                append("Hasil: BERHASIL — HTTP ").append(responseCode)
                    .append(" · redirect ").append(redirects)
                    .append(" · tertulis ").append(DownloadLog.bytes(written))
            } else {
                append("Hasil: GAGAL — ").append(error)
                    .append(" · HTTP terakhir ").append(responseCode)
                    .append(" · redirect ").append(redirects)
                    .append(" · tertulis ").append(DownloadLog.bytes(written))
                if (duplicate) {
                    append(" · DIABAIKAN di layar — duplikat, berkas bernama sama sudah tersimpan barusan")
                }
            }
        }
        DownloadLog.record(this, accountNumber(), log)
        if (error == null) {
            toastOnMain("Tersimpan di Unduhan: $name")
        } else if (!duplicate) {
            toastOnMain("Unduhan gagal: $name")
        }
        tempFile?.delete()
    }

    private fun sanitizeFileName(name: String?): String {
        if (name == null || name.trim().isEmpty()) return "unduhan"
        return name.replace('/', '_').replace('\\', '_').trim()
    }

    private fun startBlobDownload(
        view: WebView?,
        blobUrl: String,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val name = sanitizeFileName(URLUtil.guessFileName(blobUrl, contentDisposition, mimeType))
        if (view == null) {
            recordBlobLog(
                DownloadLog.urlForLog(blobUrl), name, mimeType ?: "",
                -1L, -1, 0L,
                "GAGAL — tidak ada tampilan sumber untuk membaca blob",
            )
            Toast.makeText(this, Lang.tr(this, "Unduhan gagal dimulai"),
                Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, Lang.tr(this, "Mengunduh $name"), Toast.LENGTH_SHORT).show()
        val fileNameJson = JSONObject.quote(name)
        val mimeJson = JSONObject.quote(mimeType ?: "")
        val blobUrlJson = JSONObject.quote(blobUrl)
        try {
            view.evaluateJavascript(
                blobDownloadJs(fileNameJson, mimeJson, blobUrlJson), null,
            )
        } catch (e: Exception) {
            recordBlobLog(
                DownloadLog.urlForLog(blobUrl), name, mimeType ?: "",
                -1L, -1, 0L,
                "GAGAL — evaluateJavascript melempar ${e.javaClass.simpleName}",
            )
            Toast.makeText(this, Lang.tr(this, "Unduhan gagal dimulai"),
                Toast.LENGTH_SHORT).show()
        }
    }

    private fun blobDownloadJs(
        fileNameJson: String,
        mimeJson: String,
        blobUrlJson: String,
    ): String {
        return """(function(){var id='';function fail(detail){try{MuseApkBlob.onBlobError(id,${fileNameJson},''+detail,${blobUrlJson},${mimeJson});}catch(e){}}function findSource(){try{var fn=${fileNameJson};var dot=fn.lastIndexOf('.');var ext=dot>=0?fn.substring(dot+1).toLowerCase():'';if(!ext){return '';}var es=performance.getEntriesByType('resource')||[];for(var i=es.length-1;i>=0;i--){var n=es[i].name||'';if(n.indexOf('http')!==0){continue;}var clean=n.split('?')[0].toLowerCase();if(clean.lastIndexOf('.'+ext)===clean.length-ext.length-1){return n;}}}catch(e){}return '';}function xhrFail(detail){var src=findSource();if(src){try{MuseApkBlob.onBlobSourceUrl(${fileNameJson},${mimeJson},${blobUrlJson},src,''+detail);return;}catch(e){}}fail(detail);}function stream(blob){try{var total=blob.size;id='b'+Date.now().toString(36)+Math.floor(Math.random()*1000000000);var mime=(blob.type&&blob.type.length)?blob.type:${mimeJson};if(!MuseApkBlob.onBlobBegin(id,${fileNameJson},mime,total,${blobUrlJson})){return;}var pos=0;function next(){try{if(pos>=total){MuseApkBlob.onBlobFinish(id);return;}var slice=blob.slice(pos,Math.min(pos+${BLOB_CHUNK_BYTES},total));var r=new FileReader();r.onloadend=function(){try{if(typeof r.result!=='string'||!r.result.length){fail('reader result kosong di pos '+pos);return;}var res=r.result;var i=res.indexOf(',');if(!MuseApkBlob.onBlobChunk(id,i>=0?res.substring(i+1):res)){return;}pos+=slice.size;next();}catch(e){fail('exception saat baca potongan: '+(e&&e.message?e.message:e));}};r.onerror=function(){fail('reader error di pos '+pos+': '+(r.error?(r.error.name+' '+r.error.message):'?'));};r.readAsDataURL(slice);}catch(e){fail('exception di next(): '+(e&&e.message?e.message:e));}}next();}catch(e){fail('exception di stream(): '+(e&&e.message?e.message:e));}}try{var held=null;try{var stash=window.__museapkBlobStash;held=stash?stash[${blobUrlJson}]:null;}catch(e){}if(held){stream(held);return;}var xhr=new XMLHttpRequest();xhr.open('GET',${blobUrlJson},true);xhr.responseType='blob';xhr.onload=function(){try{if(xhr.status!==200&&xhr.status!==0){fail('xhr status '+xhr.status);return;}var blob=xhr.response;if(!blob){xhrFail('xhr response kosong, status '+xhr.status);return;}stream(blob);}catch(e){fail('exception di xhr.onload: '+(e&&e.message?e.message:e));}};xhr.onerror=function(){xhrFail('xhr error, status '+xhr.status);};xhr.send();}catch(e){fail('exception: '+(e&&e.message?e.message:e));}})()"""
    }

    private fun startDataDownload(
        dataUrl: String,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val comma = dataUrl.indexOf(',')
        if (comma < 0 ||
            !dataUrl.substring(0, comma).lowercase().contains(";base64")
        ) {
            Toast.makeText(this, Lang.tr(this, "Unduhan gagal dimulai"),
                Toast.LENGTH_SHORT).show()
            return
        }
        val name = sanitizeFileName(URLUtil.guessFileName(dataUrl, contentDisposition, mimeType))
        Toast.makeText(this, Lang.tr(this, "Mengunduh $name"), Toast.LENGTH_SHORT).show()
        val logUrl = DownloadLog.urlForLog(dataUrl)
        val payload = dataUrl.substring(comma + 1)
        Thread(
            { runDataDownload(logUrl, name, mimeType, payload) },
            "data-download",
        ).start()
    }

    private fun runDataDownload(
        logUrl: String,
        name: String,
        mimeType: String?,
        base64Payload: String,
    ) {
        val log = buildString {
            append("Jalur: data-uri\n")
            append("URL: ").append(logUrl).append('\n')
            append("Berkas: ").append(name).append(" · MIME: ")
                .append(if (mimeType.isNullOrEmpty()) "-" else mimeType).append('\n')
            try {
                val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
                append("Hasil: ")
                    .append(if (saveDownloadedBytes(name, mimeType, bytes)) "BERHASIL"
                    else "GAGAL — gagal menyimpan")
                    .append(" · tertulis ").append(DownloadLog.bytes(bytes.size.toLong()))
            } catch (e: Exception) {
                append("Hasil: GAGAL — ").append(e.javaClass.simpleName)
                    .append(e.message?.let { ": $it" } ?: "")
                if (!savedRecently(name)) {
                    toastOnMain("Unduhan gagal disimpan")
                }
            }
        }
        DownloadLog.record(this, accountNumber(), log)
    }

    class BlobBridge(private val activity: BaseAccountActivity) {
        @JavascriptInterface
        fun onBlobBegin(
            id: String?,
            fileName: String?,
            mimeType: String?,
            total: Long,
            sourceUrl: String?,
        ): Boolean {
            return activity.onBlobBegin(id, fileName, mimeType, total, sourceUrl)
        }

        @JavascriptInterface
        fun onBlobChunk(id: String?, base64: String?): Boolean {
            return activity.onBlobChunk(id, base64)
        }

        @JavascriptInterface
        fun onBlobFinish(id: String?): Boolean {
            return activity.onBlobFinish(id)
        }

        @JavascriptInterface
        fun onBlobError(
            id: String?,
            fileName: String?,
            detail: String?,
            sourceUrl: String?,
            mimeType: String?,
        ) {
            activity.onBlobError(id, fileName, detail, sourceUrl, mimeType)
        }

        @JavascriptInterface
        fun onBlobSourceUrl(
            fileName: String?,
            mimeType: String?,
            blobUrl: String?,
            sourceUrl: String?,
            detail: String?,
        ) {
            activity.onBlobSourceUrl(fileName, mimeType, blobUrl, sourceUrl, detail)
        }
    }

    private fun onBlobBegin(
        id: String?,
        fileName: String?,
        mimeType: String?,
        total: Long,
        sourceUrl: String?,
    ): Boolean {
        val name = sanitizeFileName(fileName)
        val mime = mimeType ?: ""
        val logUrl = DownloadLog.urlForLog(sourceUrl)
        val duplicate = savedRecently(name)
        if (id.isNullOrEmpty() || total < 0) {
            recordBlobLog(logUrl, name, mime, total, -1, 0L,
                failureHasil(duplicate, "begin tidak valid (id/total)"))
            if (!duplicate) {
                toastOnMain("Unduhan gagal: $name")
            }
            return false
        }
        if (total > BLOB_MAX_BYTES) {
            recordBlobLog(logUrl, name, mime, total, -1, 0L,
                failureHasil(duplicate,
                    "berkas terlalu besar (batas ${DownloadLog.bytes(BLOB_MAX_BYTES)})"))
            if (!duplicate) {
                toastOnMain("Berkas terlalu besar: $name")
            }
            return false
        }
        return try {
            val cacheDir = cacheDir
            val available = StatFs(cacheDir.absolutePath).availableBytes
            if (total > 0 && available < 2 * total + 8_000_000) {
                recordBlobLog(logUrl, name, mime, total, -1, 0L,
                    failureHasil(duplicate,
                        "penyimpanan tidak cukup (bebas ${DownloadLog.bytes(available)})"))
                if (!duplicate) {
                    toastOnMain("Penyimpanan tidak cukup: $name")
                }
                return false
            }
            sweepStaleBlobTemps(cacheDir)
            val temp = File(cacheDir,
                "blobdl-" + id.replace(Regex("[^A-Za-z0-9_-]"), "") + ".part")
            blobTransfers[id] = BlobTransfer(
                name, mime, total, temp, FileOutputStream(temp), logUrl,
            )
            true
        } catch (e: Exception) {
            recordBlobLog(logUrl, name, mime, total, -1, 0L,
                failureHasil(duplicate,
                    e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")))
            if (!duplicate) {
                toastOnMain("Unduhan gagal: $name")
            }
            false
        }
    }

    private fun recordBlobLog(
        logUrl: String,
        name: String,
        mimeType: String?,
        total: Long,
        chunks: Int,
        written: Long,
        result: String,
    ) {
        val log = buildString {
            append("Jalur: blob-chunked\n")
            append("URL: ").append(logUrl).append('\n')
            append("Berkas: ").append(name).append(" · MIME: ")
                .append(if (mimeType.isNullOrEmpty()) "-" else mimeType)
                .append(" · Ukuran blob: ").append(DownloadLog.bytes(total)).append('\n')
            append("Hasil: ").append(result)
            if (chunks >= 0) {
                append(" · potongan ").append(chunks)
                    .append(" · tertulis ").append(DownloadLog.bytes(written))
            }
        }
        DownloadLog.record(this, accountNumber(), log)
    }

    private fun sweepStaleBlobTemps(dir: File) {
        try {
            val files = dir.listFiles { _, name ->
                name.startsWith("blobdl-") && name.endsWith(".part")
            } ?: return
            for (file in files) {
                val inUse = blobTransfers.values.any { it.temp == file }
                if (!inUse) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun onBlobChunk(id: String?, base64: String?): Boolean {
        val transfer = id?.let { blobTransfers[it] } ?: return false
        synchronized(transfer) {
            if (transfer.dead) return false
            return try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                transfer.out.write(bytes)
                transfer.written += bytes.size
                transfer.chunks++
                if (transfer.total > 0 && transfer.written > transfer.total) {
                    throw IllegalStateException("chunk overflow")
                }
                true
            } catch (e: Exception) {
                failBlobTransfer(id, transfer, true,
                    e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
                false
            }
        }
    }

    private fun onBlobFinish(id: String?): Boolean {
        val transfer = id?.let { blobTransfers.remove(it) } ?: return false
        var ok = false
        synchronized(transfer) {
            try {
                transfer.out.close()
            } catch (e: Exception) {
            }
            val duplicate = savedRecently(transfer.fileName)
            if (transfer.total > 0 && transfer.written != transfer.total) {
                recordBlobLog(transfer.logUrl, transfer.fileName, transfer.mimeType,
                    transfer.total, transfer.chunks, transfer.written,
                    failureHasil(duplicate,
                        "ukuran tidak cocok (diharapkan " +
                            "${DownloadLog.bytes(transfer.total)})"))
                if (!duplicate) {
                    toastOnMain("Unduhan gagal: ${transfer.fileName}")
                }
            } else {
                val moveError = moveFileToDownloads(
                    transfer.temp, transfer.fileName, transfer.mimeType,
                )
                ok = moveError == null
                if (ok) {
                    noteDownloadSaved(transfer.fileName)
                    recordBlobLog(transfer.logUrl, transfer.fileName, transfer.mimeType,
                        transfer.total, transfer.chunks, transfer.written, "BERHASIL")
                    toastOnMain("Tersimpan di Unduhan: ${transfer.fileName}")
                } else {
                    recordBlobLog(transfer.logUrl, transfer.fileName, transfer.mimeType,
                        transfer.total, transfer.chunks, transfer.written,
                        failureHasil(duplicate, "gagal menyimpan: $moveError"))
                    if (!duplicate) {
                        toastOnMain("Unduhan gagal disimpan")
                    }
                }
            }
            transfer.temp.delete()
        }
        return ok
    }

    private fun onBlobError(
        id: String?,
        fileName: String?,
        detail: String?,
        sourceUrl: String?,
        mimeType: String?,
    ) {
        val transfer = id?.let { blobTransfers.remove(it) }
        val message = if (detail.isNullOrEmpty()) "(tanpa detail dari halaman)" else detail
        if (transfer != null) {
            synchronized(transfer) {
                transfer.dead = true
                try {
                    transfer.out.close()
                } catch (e: Exception) {
                }
                transfer.temp.delete()
                val duplicate = savedRecently(transfer.fileName)
                recordBlobLog(transfer.logUrl, transfer.fileName, transfer.mimeType,
                    transfer.total, transfer.chunks, transfer.written,
                    failureHasil(duplicate, "JS: $message"))
                if (!duplicate) {
                    toastOnMain("Unduhan gagal: ${transfer.fileName}")
                }
            }
            return
        }
        val name = sanitizeFileName(fileName)
        val duplicate = savedRecently(name)
        val logUrl = DownloadLog.urlForLog(sourceUrl)
        recordBlobLog(logUrl, name, mimeType ?: "", -1L, -1, 0L,
            failureHasil(duplicate, "JS: $message"))
        if (!duplicate) {
            toastOnMain("Unduhan gagal: $name")
        }
    }

    private fun onBlobSourceUrl(
        fileName: String?,
        mimeType: String?,
        blobUrl: String?,
        sourceUrl: String?,
        detail: String?,
    ) {
        val name = sanitizeFileName(fileName)
        val mime = mimeType ?: ""
        val message = if (detail.isNullOrEmpty()) "(tanpa detail dari halaman)" else detail
        if (sourceUrl == null ||
            (!sourceUrl.startsWith("https://") && !sourceUrl.startsWith("http://"))
        ) {
            val duplicate = savedRecently(name)
            recordBlobLog(DownloadLog.urlForLog(blobUrl), name, mime, -1L, -1, 0L,
                failureHasil(duplicate, "JS: $message (sumber https pengganti tidak valid)"))
            if (!duplicate) {
                toastOnMain("Unduhan gagal: $name")
            }
            return
        }
        recordBlobLog(DownloadLog.urlForLog(blobUrl), name, mime, -1L, -1, 0L,
            "dialihkan ke sumber https ${DownloadLog.urlForLog(sourceUrl)}" +
                " — blob tidak terbaca dari halaman (JS: $message)")
        startHttpDownload(webView, sourceUrl, USER_AGENT, null, mime, -1L)
    }

    private fun failBlobTransfer(
        id: String,
        transfer: BlobTransfer,
        toast: Boolean,
        cause: String,
    ) {
        transfer.dead = true
        blobTransfers.remove(id, transfer)
        try {
            transfer.out.close()
        } catch (e: Exception) {
        }
        transfer.temp.delete()
        val duplicate = savedRecently(transfer.fileName)
        recordBlobLog(transfer.logUrl, transfer.fileName, transfer.mimeType,
            transfer.total, transfer.chunks, transfer.written,
            failureHasil(duplicate, "native: $cause"))
        if (toast && !duplicate) {
            toastOnMain("Unduhan gagal: ${transfer.fileName}")
        }
    }

    /**
     * Memindahkan berkas sementara ke folder Unduhan. Mengembalikan null bila
     * berhasil, atau pesan kesalahan bila gagal.
     */
    private fun moveFileToDownloads(file: File, name: String, mimeType: String?): String? {
        val buffer = ByteArray(65_536)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put("_display_name", name)
                    if (!mimeType.isNullOrEmpty()) put("mime_type", mimeType)
                    put("relative_path", Environment.DIRECTORY_DOWNLOADS)
                    put("is_pending", 1)
                }
                val uri = contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values,
                ) ?: return "MediaStore insert mengembalikan null"
                try {
                    FileInputStream(file).use { input ->
                        val output = contentResolver.openOutputStream(uri)
                            ?: throw IllegalStateException("no output stream")
                        output.use { out ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    val done = ContentValues().apply { put("is_pending", 0) }
                    contentResolver.update(uri, done, null, null)
                    null
                } catch (e: Exception) {
                    contentResolver.delete(uri, null, null)
                    e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
                }
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: return "direktori unduhan eksternal tidak tersedia"
                if (!dir.exists()) dir.mkdirs()
                val target = uniqueDownloadFile(dir, name)
                FileInputStream(file).use { input ->
                    FileOutputStream(target).use { out ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                        }
                    }
                }
                null
            }
        } catch (e: Exception) {
            e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
        }
    }

    private fun toastOnMain(text: String) {
        bcHandler.post {
            Toast.makeText(this, Lang.tr(this, text), Toast.LENGTH_LONG).show()
        }
    }

    private fun saveDownloadedBytes(name: String, mimeType: String?, bytes: ByteArray): Boolean {
        val ok = writeBytesToDownloads(this, name, mimeType, bytes)
        if (ok) {
            noteDownloadSaved(name)
            toastOnMain("Tersimpan di Unduhan: $name")
        } else if (!savedRecently(name)) {
            toastOnMain("Unduhan gagal disimpan")
        }
        return ok
    }

    private fun handleUrl(uri: Uri): Boolean {
        val scheme = uri.scheme
        if (scheme == null || scheme == "http" || scheme == "https" ||
            scheme == "about" || scheme == "data" || scheme == "blob" ||
            scheme == "javascript"
        ) {
            return false
        }
        openExternal(uri)
        return true
    }

    private fun openExternal(uri: Uri) {
        try {
            val intent = if (uri.scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            startActivity(intent)
        } catch (e: Exception) {
        }
    }

    class AvatarBridge(private val activity: BaseAccountActivity) {
        @JavascriptInterface
        fun onProbe(json: String?) {
            activity.onAvatarProbe(json)
        }
    }

    private fun runProbe(view: WebView) {
        try {
            view.evaluateJavascript(PROBE_JS, null)
        } catch (e: Exception) {
        }
    }

    private fun onAvatarProbe(json: String?) {
        try {
            if (json == null) return
            val obj = JSONObject(json)
            val score = obj.optInt("score", 0)
            val rawAvatar = obj.optString("avatar", null)
            val avatar = if (rawAvatar == null || rawAvatar == "null") null else rawAvatar
            if (score >= AVATAR_SCORE_MIN && !avatar.isNullOrEmpty()) {
                SlotStore.markHasAccount(this, accountNumber())
                if (bestAvatarUrl == null || score > bestAvatarScore) {
                    bestAvatarScore = score
                    bestAvatarUrl = avatar
                    downloadAvatar(avatar)
                }
            }
        } catch (e: Exception) {
        }
    }

    fun checkSessionCookie() {
        try {
            val cookie = CookieManager.getInstance().getCookie(HOME_URL) ?: return
            val lower = cookie.lowercase()
            if (lower.contains("session") || lower.contains("auth") ||
                lower.contains("token")
            ) {
                SlotStore.markHasAccount(this, accountNumber())
            }
        } catch (e: Exception) {
        }
    }

    private fun downloadAvatar(url: String) {
        Thread({ fetchAvatar(url) }, "avatar-fetch").start()
    }

    private fun fetchAvatar(url: String) {
        try {
            val bytes: ByteArray
            if (url.startsWith("data:image")) {
                val comma = url.indexOf(',')
                if (comma < 0) return
                bytes = Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
            } else {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                conn.setRequestProperty("User-Agent", USER_AGENT)
                CookieManager.getInstance().getCookie(url)?.let {
                    conn.setRequestProperty("Cookie", it)
                }
                conn.connect()
                if (conn.responseCode / 100 != 2) return
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8_192)
                var total = 0
                conn.inputStream.use { input ->
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        total += read
                        if (total > 2_000_000) return
                        buffer.write(chunk, 0, read)
                    }
                }
                bytes = buffer.toByteArray()
            }
            if (bytes.isNotEmpty() &&
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null
            ) {
                SlotStore.saveAvatarBytes(this, accountNumber(), bytes)
            }
        } catch (e: Exception) {
        }
    }

    fun accWatchProbe(force: Boolean) {
        val main = webView
        if (main == null || !mainStarted || usageRunning || bcActive) return
        if (!SlotStore.hasAccount(this, accountNumber()) &&
            !SlotStore.hasAvatar(this, accountNumber())
        ) {
            return
        }
        val url = main.url
        if (url == null || !url.contains("muse.ai")) return
        try {
            main.evaluateJavascript(ACC_WATCH_JS) { value ->
                onAccWatchResult(value, force)
            }
        } catch (e: Exception) {
        }
    }

    private fun onAccWatchResult(json: String?, force: Boolean) {
        val text = decodeJsText(json) ?: return
        try {
            val obj = JSONObject(text)
            if (!obj.optBoolean("login", false)) return
            val sig = obj.optString("sig", "")
            if (sig.isEmpty()) return
            val convMap = LinkedHashMap<String, String>()
            val cmap = obj.optJSONArray("cmap")
            if (cmap != null) {
                for (i in 0 until cmap.length()) {
                    val pair = cmap.optJSONArray(i)
                    if (pair != null && pair.length() >= 2) {
                        convMap[pair.optString(0)] = pair.optString(1)
                    }
                }
            }
            val baseline = SlotStore.readAccBaseline(this, accountNumber())
            if (baseline == null) {
                SlotStore.writeAccBaseline(this, accountNumber(), sig)
                if (SlotStore.readAccSeen(this, accountNumber()) == null) {
                    SlotStore.writeAccSeen(this, accountNumber(), convMap)
                    SlotStore.setUnreadCount(this, accountNumber(), 0)
                }
                return
            }
            if (!force && !accForeground) {
                if (sig == baseline) return
                SlotStore.writeAccBaseline(this, accountNumber(), sig)
                val seen = SlotStore.readAccSeen(this, accountNumber())
                var changed = 0
                for ((id, title) in convMap) {
                    val old = seen?.get(id)
                    if (old == null || old != title) {
                        changed++
                    }
                }
                val unread = if (changed != 0) changed else 1
                SlotStore.setUnreadCount(this, accountNumber(), unread)
                if (!SlotStore.accNotifyEnabled(this)) return
                val now = System.currentTimeMillis()
                if (now - accLastNotifyAt < ACC_NOTIFY_COOLDOWN_MS) return
                accLastNotifyAt = now
                AccNotify.post(
                    this, accountNumber(), slotDisplayName(),
                    obj.optString("conv", ""),
                )
                return
            }
            SlotStore.writeAccBaseline(this, accountNumber(), sig)
            SlotStore.writeAccSeen(this, accountNumber(), convMap)
            SlotStore.setUnreadCount(this, accountNumber(), 0)
        } catch (e: Exception) {
        }
    }

    fun maybeStartUsageProbe() {
        if (usageStarted) return
        if (!SlotStore.hasAccount(this, accountNumber()) &&
            !SlotStore.hasAvatar(this, accountNumber())
        ) {
            return
        }
        usageStarted = true
        startUsageProbe(usageForced)
    }

    private fun startUsageProbe(forced: Boolean) {
        if (usageRunning || isFinishing) return
        if (!forced) {
            val usage = SlotStore.readUsage(this, accountNumber())
            if (usage != null && System.currentTimeMillis() - usage.at < USAGE_STALE_MS) {
                return
            }
        }
        if (usageView == null) {
            val probe = WebView(this)
            probe.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                safeBrowsingEnabled = true
                builtInZoomControls = false
                userAgentString = USER_AGENT
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
            }
            CookieManager.getInstance().setAcceptThirdPartyCookies(probe, true)
            probe.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val scheme = request.url.scheme
                    return !(scheme == "http" || scheme == "https" || scheme == "about" ||
                        scheme == "data" || scheme == "blob")
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    if (usageRunning && !usageTicking) {
                        usageTicking = true
                        bcHandler.postDelayed(usageNavTick, 2_000L)
                    }
                }
            }
            val metrics = resources.displayMetrics
            root?.addView(probe, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ))
            probe.measure(
                View.MeasureSpec.makeMeasureSpec(
                    metrics.widthPixels, View.MeasureSpec.EXACTLY,
                ),
                View.MeasureSpec.makeMeasureSpec(
                    metrics.heightPixels, View.MeasureSpec.EXACTLY,
                ),
            )
            probe.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
            usageView = probe
        }
        usageRunning = true
        WorkStatusStore.markProbeRunning(this, accountNumber())
        usageNavTicks = 0
        usageTicking = false
        usageSkipped = false
        probeFailReason = null
        probeLastResult = null
        probeLastText = null
        usageView?.onResume()
        usageView?.resumeTimers()
        probeLogStart(forced)
        showSyncOverlay()
        bcHandler.removeCallbacks(usageTimeoutRunnable)
        bcHandler.postDelayed(usageTimeoutRunnable, USAGE_TIMEOUT_MS)
        usageView?.loadUrl(HOME_URL)
    }

    private fun showSyncOverlay() {
        val frame = root ?: return
        if (syncOverlay != null) return
        val theme = AppTheme.of(this)
        val overlay = FrameLayout(this).apply {
            background = AuroraBackground(theme, false)
            isClickable = true
            isFocusable = true
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        overlay.addView(column, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
        ).apply { gravity = Gravity.CENTER })
        val mark = LoadingMark(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
        }
        column.addView(mark)
        val title = TextView(this).apply {
            text = Lang.tr(this@BaseAccountActivity, "Menyinkronkan pemakaian…")
            setTextColor(theme.textPrimary)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(BC_SEND_MAX_ATTEMPTS) }
        }
        column.addView(title)
        val slotName = TextView(this).apply {
            text = slotDisplayName()
            setTextColor(theme.textMuted)
            textSize = 13f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(BC_PHASE_VERIFY) }
        }
        column.addView(slotName)
        val skip = TextView(this).apply {
            text = Lang.tr(this@BaseAccountActivity, "Lewati")
            setTextColor(theme.textPrimary)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(9), dp(24), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(theme.pillGlassFill)
                setStroke(dp(1), theme.pillGlassStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(28) }
            setOnClickListener { skipUsageSync() }
        }
        column.addView(skip)
        frame.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        syncOverlay = overlay
        if (mainStarted && webView != null) {
            webView?.onPause()
            mainPausedForSync = true
        }
    }

    private fun hideSyncOverlay() {
        val overlay = syncOverlay
        if (overlay != null) {
            try {
                root?.removeView(overlay)
            } catch (e: Exception) {
            }
            syncOverlay = null
        }
        if (mainPausedForSync && webView != null) {
            webView?.onResume()
            mainPausedForSync = false
        }
    }

    private fun skipUsageSync() {
        if (!usageRunning) return
        usageSkipped = true
        probeFailReason = "dilewati pengguna (tombol Lewati)"
        finishUsageProbe(false)
    }

    private fun slotDisplayName(): String {
        val customName = getSharedPreferences("slot_names", Context.MODE_PRIVATE)
            .getString("name_" + accountNumber(), null)
        return Lang.slotDisplay(this, customName, accountNumber())
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).roundToInt()
    }

    fun onUsageNavResult(json: String?) {
        if (!usageRunning) return
        try {
            if (json == null) return
            val obj = JSONObject(JSONTokener(json).nextValue().toString())
            probeLogStep(obj)
            if (obj.optString("state", "") == "found") {
                val url = obj.optString("url", "")
                val text = obj.optString("text", "")
                if (url.contains("muse.ai") && UsageParser.hasUsageSignal(text)) {
                    val result = UsageParser.parse(text)
                    if (result.core()) {
                        probeLastResult = result
                        probeLastText = text
                        saveUsageResult(result)
                        finishUsageProbe(true)
                    }
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun saveUsageResult(result: UsageParser.Result) {
        val usage = SlotStore.Usage().apply {
            plan = result.plan
            weekly = result.weekly
            reset = result.reset
            extra = result.extra
            expiry = result.expiry
            at = System.currentTimeMillis()
        }
        SlotStore.saveUsage(this, accountNumber(), usage)
    }

    fun finishUsageProbe(success: Boolean) {
        if (!usageRunning) return
        usageRunning = false
        WorkStatusStore.clearProbeRunning(this, accountNumber())
        usageTicking = false
        bcHandler.removeCallbacks(usageTimeoutRunnable)
        bcHandler.removeCallbacks(usageNavTick)
        val result = probeLastResult
        if (success && result != null) {
            probeLogLine(
                "outcome: BERHASIL plan=${dash(result.plan)} weekly=${dash(result.weekly)} " +
                    "reset=${dash(result.reset)} extra=${dash(result.extra)} " +
                    "expiry=${dash(result.expiry)}",
            )
        } else {
            probeLogLine(
                "outcome: GAGAL " +
                    (probeFailReason ?: "seksi Usage tidak ditemukan"),
            )
        }
        captureProbeArtefacts()
        hideSyncOverlay()
        if (!mainStarted) {
            startMainWebView()
        }
        if (usageForced) {
            if (!usageSkipped) {
                val message = if (success) {
                    "Pemakaian diperbarui"
                } else {
                    "Pemakaian belum terbaca dari halaman akun"
                }
                Toast.makeText(this, Lang.tr(this, message), Toast.LENGTH_SHORT).show()
            }
            if (success || usageReturn) {
                bcHandler.postDelayed(
                    { finish() },
                    if (usageReturn) 1_300L else 900L,
                )
            }
        }
    }

    private fun dash(value: String?): String {
        return value ?: "-"
    }

    private fun probeLogStart(forced: Boolean) {
        SlotStore.probeShotFile(this, accountNumber()).delete()
        SlotStore.probeTextFile(this, accountNumber()).delete()
        probeLogBuf = StringBuilder()
        val width = usageView?.width ?: 0
        val height = usageView?.height ?: 0
        probeLogLine("probe view: ${width}x${height}px")
        probeLogLine("trigger: " + if (forced) "Perbarui" else "slot-open auto")
    }

    private fun probeLogLine(line: String) {
        val buf = probeLogBuf ?: return
        buf.append(line).append('\n')
        try {
            FileOutputStream(SlotStore.probeLogFile(this, accountNumber())).use { out ->
                out.write(buf.toString().toByteArray(Charsets.UTF_8))
            }
        } catch (e: Exception) {
        }
    }

    private fun probeLogStep(obj: JSONObject) {
        val survey = obj.optJSONArray("survey")
        if (survey != null) {
            for (i in 0 until survey.length()) {
                probeLogLine("el: " + survey.optString(i, ""))
            }
        }
        val state = obj.optString("state", "")
        val action = when {
            state == "found" -> "extracted text"
            state == "acted" -> {
                val what = obj.optString("what", "")
                when {
                    what == "general" -> "clicked General row"
                    what == "settings" -> "clicked Settings row"
                    what == "menubottomnav" -> {
                        val el = obj.optString("mel", "")
                        "clicked menu via bottom-right nav" +
                            (if (el.isEmpty()) "" else " el: $el")
                    }
                    what == "menulabel" -> "clicked menu via label"
                    what == "menuheader" -> "clicked menu via header"
                    what.startsWith("menuzone") ->
                        "clicked menu via zone candidate " + what.substring(8)
                    what == "closedialog" -> {
                        val dlg = obj.optString("dlg", "").ifEmpty { "?" }
                        val via = when (obj.optString("dm", "")) {
                            "closebtn" -> " via close control"
                            "escape" -> " via Escape"
                            "scrim" -> " via scrim click"
                            else -> ""
                        }
                        "closed stray dialog ($dlg)$via"
                    }
                    what.startsWith("menu") ->
                        "clicked menu trigger candidate " + what.substring(4)
                    else -> "clicked $what"
                }
            }
            else -> "idle"
        }
        probeLogLine(
            "step ${obj.optInt("tick", usageNavTicks)} " +
                "url=${obj.optString("url", "")} " +
                "len=${obj.optInt("len", -1)} " +
                "Settings=${obj.optInt("fS", 0)} " +
                "General=${obj.optInt("fG", 0)} " +
                "Usage=${obj.optInt("fU", 0)} " +
                "plan=${obj.optInt("fP", 0)} " +
                "%used=${obj.optInt("fPct", 0)} " +
                "action=$action",
        )
    }

    private fun captureProbeArtefacts() {
        val view = usageView ?: return
        captureProbeShot(view)
        val lastText = probeLastText
        if (lastText != null) {
            writeProbeText(lastText)
        }
        try {
            view.evaluateJavascript(
                "(function(){try{return document.body?(document.body.innerText||''):'';}" +
                    "catch(e){return '';}})()",
            ) { value ->
                val text = decodeJsText(value)
                if (!text.isNullOrEmpty()) {
                    writeProbeText(text)
                }
                teardownUsageView(view)
            }
            bcHandler.postDelayed({ teardownUsageView(view) }, BC_INSERT_RETRY_MS)
        } catch (e: Exception) {
            teardownUsageView(view)
        }
    }

    private fun captureProbeShot(view: WebView) {
        try {
            val width = view.width
            val height = view.height
            if (width > 0 && height > 0) {
                var bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                if (bitmapBlank(bitmap)) {
                    val picture = view.capturePicture()
                    if (picture != null && picture.width > 0 && picture.height > 0) {
                        val scale = min(
                            1.0f,
                            min(2048.0f / picture.width, 8192.0f / picture.height),
                        )
                        val fallback = Bitmap.createBitmap(
                            max(1, (picture.width * scale).roundToInt()),
                            max(1, (picture.height * scale).roundToInt()),
                            Bitmap.Config.ARGB_8888,
                        )
                        val canvas = Canvas(fallback)
                        canvas.scale(scale, scale)
                        picture.draw(canvas)
                        if (!bitmapBlank(fallback)) {
                            bitmap = fallback
                        }
                    }
                }
                FileOutputStream(SlotStore.probeShotFile(this, accountNumber())).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun bitmapBlank(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        val pixel = bitmap.getPixel(width / 2, height / 2)
        val stepX = max(1, width / SLOT_TOTAL)
        val stepY = max(1, height / SLOT_TOTAL)
        var x = 0
        while (x < width) {
            var y = 0
            while (y < height) {
                if (bitmap.getPixel(x, y) != pixel) return false
                y += stepY
            }
            x += stepX
        }
        return true
    }

    private fun writeProbeText(text: String) {
        try {
            val trimmed = if (text.length > 6000) text.substring(0, 6000) else text
            FileOutputStream(SlotStore.probeTextFile(this, accountNumber())).use { out ->
                out.write(trimmed.toByteArray(Charsets.UTF_8))
            }
        } catch (e: Exception) {
        }
    }

    private fun decodeJsText(value: String?): String? {
        if (value == null) return null
        return try {
            val parsed = JSONTokener(value).nextValue()
            if (parsed is String) parsed else null
        } catch (e: Exception) {
            null
        }
    }

    private fun teardownUsageView(view: WebView) {
        if (usageView == view) {
            usageView = null
        }
        try {
            root?.removeView(view)
        } catch (e: Exception) {
        }
        try {
            view.destroy()
        } catch (e: Exception) {
        }
    }

    private fun wipeDataDirectory() {
        deleteRecursive(File(applicationInfo.dataDir, "app_webview_acc" + accountNumber()))
    }

    private fun deleteRecursive(file: File?) {
        if (file == null || !file.exists()) return
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursive(it) }
        }
        file.delete()
    }

    private fun clearWebStorage() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.removeAllCookies(null)
        cookieManager.flush()
        WebStorage.getInstance().deleteAllData()
        webView?.apply {
            clearCache(true)
            clearHistory()
            clearFormData()
        }
        SlotStore.clear(this, accountNumber())
    }

    fun handlePermissionRequest(request: PermissionRequest) {
        val missing = ArrayList<String>()
        for (resource in request.resources) {
            if (resource == PermissionRequest.RESOURCE_AUDIO_CAPTURE &&
                checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(android.Manifest.permission.RECORD_AUDIO)
            } else if (resource == PermissionRequest.RESOURCE_VIDEO_CAPTURE &&
                checkSelfPermission(android.Manifest.permission.CAMERA) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(android.Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            request.grant(request.resources)
        } else {
            pendingPermissionRequest = request
            requestPermissions(missing.toTypedArray(), REQ_PERMISSIONS)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMISSIONS) return
        val pending = pendingPermissionRequest ?: return
        pendingPermissionRequest = null
        val granted = ArrayList<String>()
        for (resource in pending.resources) {
            when (resource) {
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        granted.add(resource)
                    }
                }
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                    if (checkSelfPermission(android.Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        granted.add(resource)
                    }
                }
                else -> granted.add(resource)
            }
        }
        if (granted.isEmpty()) {
            pending.deny()
        } else {
            pending.grant(granted.toTypedArray())
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_FILE_CHOOSER && fileCallback != null) {
            val result = if (resultCode == Activity.RESULT_OK && data != null) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else {
                null
            }
            fileCallback?.onReceiveValue(result)
            fileCallback = null
        }
    }

    class BroadcastBridge(private val activity: BaseAccountActivity) {
        @JavascriptInterface
        fun onEvent(json: String?) {
            activity.onBroadcastEvent(json)
        }
    }

    private fun startBroadcast(intent: Intent?) {
        if (intent == null) return
        val message = intent.getStringExtra(EXTRA_BROADCAST_MESSAGE)
        val jobId = intent.getLongExtra(EXTRA_BROADCAST_JOB, 0L)
        intent.removeExtra(EXTRA_BROADCAST_MESSAGE)
        intent.removeExtra(EXTRA_BROADCAST_JOB)
        intent.removeExtra(EXTRA_BROADCAST_HIDDEN)
        if (message.isNullOrBlank()) return
        if (!BroadcastService.isActiveJob(this, jobId)) {
            bcBackground = false
            hideBcOverlay()
            return
        }
        if (!BroadcastStore.claimAttempt(this, jobId, accountNumber())) return
        bcMessage = message
        bcJobId = jobId
        bcActive = true
        bcFinished = false
        bcPhase = BC_PHASE_DETECT
        bcStartUrl = null
        bcDetectAttempts = 0
        bcInsertAttempts = 0
        bcSendAttempts = 0
        bcVerifyAttempts = 0
        bcSendClicks = 0
        bcLastSendClickAt = 0L
        bcLastSendReason = ""
        bcVerifyClearStreak = 0
        bcVerifyFoundStreak = 0
        bcVerifySettledStreak = 0
        bcHandler.removeCallbacks(bcTimeoutRunnable)
        bcHandler.postDelayed(bcTimeoutRunnable, BC_TIMEOUT_MS)
        bcHandler.removeCallbacks(bcDetectTick)
        bcHandler.removeCallbacks(bcSendTick)
        bcHandler.removeCallbacks(bcVerifyTick)
        webView?.apply {
            onResume()
            resumeTimers()
            setRendererPriority(this, true)
        }
        bcHandler.postDelayed(bcDetectTick, BC_SEND_POLL_MS)
    }

    private fun evalBc(js: String) {
        val main = webView ?: return
        try {
            main.evaluateJavascript(js, null)
        } catch (e: Exception) {
        }
    }

    private fun bcVerifyJs(): String {
        val firstLine = bcMessage?.split("\n", limit = 2)?.get(0) ?: ""
        return BC_VERIFY_JS
            .replace("__NEEDLE__", JSONObject.quote(firstLine))
            .replace("__CLICKED_BEFORE__", if (bcSendClicks > 0) "true" else "false")
    }

    private fun runBcInsert() {
        if (!bcActive || bcFinished) return
        evalBc(BC_INSERT_JS.replace("__TEXT__", JSONObject.quote(bcMessage)))
    }

    private fun bcSendJs(): String {
        val now = System.currentTimeMillis()
        val clickedBefore = bcSendClicks > 0
        val allowClick = bcSendClicks == 0 ||
            (bcSendClicks < 2 && now - bcLastSendClickAt >= 7_000L)
        if (allowClick) {
            bcSendClicks++
            bcLastSendClickAt = now
        }
        val firstLine = bcMessage?.split("\n", limit = 2)?.get(0) ?: ""
        return BC_SEND_JS
            .replace("__ALLOW_CLICK__", if (allowClick) "true" else "false")
            .replace("__NEEDLE__", JSONObject.quote(firstLine))
            .replace("__CLICKED_BEFORE__", if (clickedBefore) "true" else "false")
    }

    private fun runBcInsertCheck() {
        if (!bcActive || bcFinished || bcPhase != BC_PHASE_INSERT) return
        evalBc(BC_INSERT_CHECK_JS.replace("__TEXT__", JSONObject.quote(bcMessage)))
    }

    private fun onBroadcastEvent(json: String?) {
        bcHandler.post { json?.let { handleBcEvent(it) } }
    }

    private fun handleBcEvent(json: String) {
        if (!bcActive || bcFinished) return
        try {
            val obj = JSONObject(json)
            val step = obj.optString("step", "")
            when {
                step == "detect" && bcPhase == BC_PHASE_DETECT -> {
                    when (obj.optString("state", "")) {
                        "login" -> bcFail("belum login")
                        "composer" -> {
                            bcPhase = BC_PHASE_INSERT
                            bcHandler.removeCallbacks(bcDetectTick)
                            bcStartUrl = obj.optString("url", "")
                            bcInsertAttempts = 0
                            runBcInsert()
                        }
                    }
                    return
                }
                step == "insert" && bcPhase == BC_PHASE_INSERT -> {
                    if (obj.optBoolean("ok", false)) {
                        bcHandler.postDelayed({ runBcInsertCheck() }, 450L)
                        return
                    }
                    bcInsertAttempts++
                    if (bcInsertAttempts >= BC_INSERT_MAX_ATTEMPTS) {
                        bcFail("teks tidak masuk composer")
                    } else {
                        bcHandler.postDelayed({ runBcInsert() }, BC_INSERT_RETRY_MS)
                    }
                    return
                }
                step == "insertcheck" && bcPhase == BC_PHASE_INSERT -> {
                    if (obj.optBoolean("ok", false)) {
                        bcPhase = BC_PHASE_SEND
                        bcSendAttempts = 0
                        bcHandler.removeCallbacks(bcSendTick)
                        bcHandler.postDelayed(bcSendTick, 700L)
                        return
                    }
                    bcInsertAttempts++
                    if (bcInsertAttempts >= BC_INSERT_MAX_ATTEMPTS) {
                        bcFail("teks tidak bertahan di composer")
                    } else {
                        bcHandler.postDelayed({ runBcInsert() }, BC_INSERT_RETRY_MS)
                    }
                    return
                }
                step == "send" && bcPhase == BC_PHASE_SEND -> {
                    if (!obj.optBoolean("clicked", false) &&
                        obj.optString("reason", "") != "stillready" &&
                        bcSendClicks > 0 &&
                        System.currentTimeMillis() - bcLastSendClickAt < 2_000L
                    ) {
                        bcSendClicks--
                    }
                    if (!obj.optBoolean("ok", false)) {
                        bcLastSendReason = when (obj.optString("reason", "")) {
                            "notready" -> "tombol kirim belum aktif"
                            "nocomposer" -> "composer hilang sebelum kirim"
                            "stillready" -> "pesan belum terkirim"
                            else -> "gagal mengirim"
                        }
                    }
                    if (obj.optBoolean("ok", false)) {
                        bcPhase = BC_PHASE_VERIFY
                        bcHandler.removeCallbacks(bcSendTick)
                        bcVerifyAttempts = 0
                        bcVerifyClearStreak = 0
                        bcVerifyFoundStreak = 0
                        bcVerifySettledStreak = 0
                        bcHandler.postDelayed(bcVerifyTick, 900L)
                    }
                    return
                }
                step == "verify" && bcPhase == BC_PHASE_VERIFY -> {
                    val found = obj.optBoolean("found", false)
                    val composerPresent = obj.optBoolean("composerPresent", false)
                    val composerClear = obj.optBoolean("composerClear", false)
                    val composerTextGone = obj.optBoolean("composerTextGone", false)
                    val isLogin = obj.optBoolean("isLogin", false)
                    val sendDisabled = obj.optString("sendState", "missing") != "enabled"
                    val url = obj.optString("url", "")
                    val urlChanged = !bcStartUrl.isNullOrEmpty() && url.isNotEmpty() &&
                        url != bcStartUrl
                    bcVerifyClearStreak =
                        if (composerPresent && composerClear && !isLogin) {
                            bcVerifyClearStreak + 1
                        } else {
                            0
                        }
                    bcVerifyFoundStreak =
                        if (!found || isLogin) 0 else bcVerifyFoundStreak + 1
                    bcVerifySettledStreak =
                        if (composerPresent && composerTextGone && sendDisabled && !isLogin) {
                            bcVerifySettledStreak + 1
                        } else {
                            0
                        }
                    val strongSignal = !isLogin &&
                        ((found && (composerClear || composerTextGone || urlChanged)) ||
                            (composerClear && urlChanged))
                    var weakSignal = true
                    if (isLogin ||
                        ((bcVerifyClearStreak < 2 || bcVerifySettledStreak < 2) &&
                            ((bcVerifyFoundStreak < 2 || !sendDisabled) &&
                                bcVerifyClearStreak < 3))
                    ) {
                        weakSignal = false
                    }
                    if (strongSignal || weakSignal) {
                        bcSuccess()
                    }
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun bcSuccess() {
        bcFinish(true, null)
    }

    private fun bcFail(reason: String) {
        bcFinish(false, reason)
    }

    private fun bcFinish(success: Boolean, reason: String?) {
        if (bcFinished) return
        bcFinished = true
        bcHandler.removeCallbacks(bcTimeoutRunnable)
        bcHandler.removeCallbacks(bcDetectTick)
        bcHandler.removeCallbacks(bcSendTick)
        bcHandler.removeCallbacks(bcVerifyTick)
        BroadcastStore.writeResult(this, bcJobId, accountNumber(), success, reason)
        bcActive = false
        if (bcBackground) {
            val jobId = bcJobId
            bcHandler.postDelayed({
                if (bcBackground && bcFinished && !bcActive && bcJobId == jobId &&
                    accForeground
                ) {
                    try {
                        openBroadcastActivity()
                    } catch (e: Exception) {
                    }
                }
            }, 6_000L)
        } else {
            bcHandler.postDelayed({ finish() }, 600L)
        }
    }

    private fun openBroadcastActivity() {
        val intent = Intent(this, BroadcastActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        startActivity(
            intent,
            ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle(),
        )
    }

    override fun finish() {
        super.finish()
        if (bcBackground) {
            overridePendingTransition(0, 0)
        } else {
            NavAnim.pop(this)
        }
    }

    override fun onBackPressed() {
        if (bcBackground && bcOverlay != null) {
            try {
                openBroadcastActivity()
                return
            } catch (e: Exception) {
                moveTaskToBack(true)
                return
            }
        }
        val popup = popupWebView
        if (popup != null) {
            if (popup.canGoBack()) {
                popup.goBack()
            } else {
                closePopup()
            }
            return
        }
        val main = webView
        if (main != null && main.canGoBack()) {
            main.goBack()
            return
        }
        SlotStore.markWarmSince(this, accountNumber())
        if (!moveTaskToBack(true)) {
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.saveState(outState)
    }

    override fun onPause() {
        accForeground = false
        bcHandler.postDelayed({ accWatchProbe(true) }, 6_000L)
        bcHandler.postDelayed({ accWatchProbe(true) }, 25_000L)
        val main = webView
        if (main != null) {
            if (!bcActive || bcFinished) {
                setRendererPriority(main, false)
                main.onPause()
            } else {
                main.onResume()
                main.resumeTimers()
                setRendererPriority(main, true)
            }
        }
        val popup = popupWebView
        if (popup != null) {
            setRendererPriority(popup, false)
            popup.onPause()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val theme = AppTheme.of(this)
        AppTheme.applyChrome(this)
        if (root != null && !bcBackground) {
            root?.setBackgroundColor(theme.bg)
        }
        webView?.setBackgroundColor(theme.bg)
        accForeground = true
        if (bcBackground && bcActive && !bcFinished) {
            BroadcastStore.writeFrontAck(this, bcJobId, accountNumber())
            BroadcastStore.writePresence(this, bcJobId)
        } else if (bcOverlay != null && !bcActive) {
            bcBackground = false
            hideBcOverlay()
        }
        bcHandler.postDelayed({ accWatchProbe(false) }, 3_500L)
        webView?.apply {
            setRendererPriority(this, true)
            onResume()
        }
        popupWebView?.apply {
            setRendererPriority(this, true)
            onResume()
        }
    }

    override fun onStop() {
        if (!isFinishing) {
            SlotStore.markWarmSince(this, accountNumber())
        }
        super.onStop()
    }

    override fun onDestroy() {
        bcHandler.removeCallbacksAndMessages(null)
        if (closeReceiverRegistered) {
            try {
                unregisterReceiver(closeReceiver)
            } catch (e: Exception) {
            }
            closeReceiverRegistered = false
        }
        SlotStore.clearWarm(this, accountNumber())
        usageView?.destroy()
        usageView = null
        usageRunning = false
        WorkStatusStore.clearProbeRunning(this, accountNumber())
        closePopup()
        webView?.destroy()
        webView = null
        super.onDestroy()
    }
}

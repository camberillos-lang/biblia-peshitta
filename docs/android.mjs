import {read,writeMany} from './almacen.mjs';
import {nextReminder,scheduleSettings} from './horarios.mjs';
import {sequenceState,markSequenceRead} from './secuencia.mjs';
import {notifiedAnchor} from './azar.mjs';
import {keyOf} from './personal.mjs';

export const enAndroidNativo=()=>typeof globalThis.AndroidPeshitta?.programar==='function';
export async function activarAndroid(A,p){
  if(!enAndroidNativo())throw Error('No está disponible el módulo de avisos de Android.');
  const permission=globalThis.AndroidPeshitta.permiso();
  if(permission==='denied')throw Error('Habilita las notificaciones en los ajustes de Android.');
  const state={enabled:true,local:true};
  await writeMany('dispositivo',[['push',state]]);
  A.push=state;
  await actualizarAndroid(A,p);
  return A.push;
}
export async function apagarAndroid(A){
  globalThis.AndroidPeshitta?.detener();
  const state={enabled:false,local:true};
  await writeMany('dispositivo',[['push',state]]);
  A.push=state;
  return state;
}
export async function actualizarAndroid(A,p=A.data.prefs){
  if(!enAndroidNativo()||!A.corpus||!A.push?.enabled)return;
  const state=await sequenceState(A.corpus,A.F,p.noticeSource);
  const verse=state.current;
  if(!verse)return;
  const shown=notifiedAnchor(A.F,verse,p.noticeLength),schedule=scheduleSettings(p.schedule);
  const body=A.F.slice(shown)+'\n'+A.F.reference(shown)+(keyOf(shown)!==keyOf(verse)?'\nAbre la app para leer el pasaje completo.':'');
  const route='#aviso/'+encodeURIComponent(JSON.stringify(shown));
  const out=[];let cursor=Date.now(),seen=[];
  for(let i=0;i<30;i++){
    const event=nextReminder(schedule,cursor,'android-peshitta',seen);
    out.push({id:event.id,at:event.at,cuerpo:body,ruta:route});
    seen.push(event);cursor=event.at;
  }
  globalThis.AndroidPeshitta.programar(JSON.stringify(out));
  A.push={enabled:true,local:true,nextAt:out[0]?.at||null,until:out.at(-1)?.at||null};
  await writeMany('dispositivo',[['push',A.push]]);
}
export async function recibirAndroid(A) {
  if(!enAndroidNativo()||!A.corpus)return;
  const raw=globalThis.AndroidPeshitta.tomarAccion();
  if(!raw)return;
  try{
    const intent=JSON.parse(raw);
    if(intent.accion==='leido'){
      const state=await sequenceState(A.corpus,A.F,A.data.prefs.noticeSource);
      if(state.current){
        const result=await markSequenceRead(A.corpus,A.F,A.data.prefs.noticeSource,state.current);
        if(result.changed&&A.push?.enabled)await actualizarAndroid(A);
        if(result.current)A.go('aviso/'+encodeURIComponent(JSON.stringify(result.current)),true);
      }
    }else if(intent.accion==='contexto'&&typeof intent.ruta==='string'&&intent.ruta.startsWith('#aviso/'))
      A.go('pasaje/'+intent.ruta.slice(7),true);
    else if(typeof intent.ruta==='string'&&intent.ruta.startsWith('#aviso/'))
      A.go(intent.ruta.slice(1),true);
    else if(typeof intent.ruta==='string'&&intent.ruta.startsWith('#pasaje/'))
      A.go(intent.ruta.slice(1),true);
  }catch(err){A.error(err);}
}

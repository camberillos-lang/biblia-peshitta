// Secuencia de lectura: solo avanza cuando el usuario confirma "Leído".
// No modifica los textos de la edición ni los fragmentos guardados.
import {read,change} from './almacen.mjs';
import {keyOf} from './personal.mjs';

export const SEQUENCE_KEY='secuencia-avisos';
const identity=anchor=>[anchor.start.b,anchor.start.c,anchor.start.v].join('|');
function eligible(corpus,scope={scope:'all',books:[]}) {
  const result=[];
  for(const book of corpus.books){
    if(scope.scope==='books'&&!scope.books?.includes(book.id))continue;
    if(['AT','NT'].includes(scope.scope)&&book.group!==scope.scope)continue;
    for(const chapter of book.chapters)for(const verse of chapter.verses){
      if(typeof verse.t==='string'&&verse.t.trim()&&!verse.unresolved)
        result.push({b:book.id,c:chapter.n,v:verse.n});
    }
  }
  return result;
}
export function nextInSequence(corpus,F,source,current=null) {
  const options=eligible(corpus,source);
  if(!options.length)return null;
  const key=current?identity(current):null;
  const i=key?options.findIndex(o=>[o.b,o.c,o.v].join('|')===key):-1;
  const x=options[(i+1)%options.length];
  return F.whole(x.b,x.c,x.v);
}
export async function sequenceState(corpus,F,source) {
  return change('dispositivo',SEQUENCE_KEY,old=>{
    const state=old&&old.source===corpus.source.sha256?old:{source:corpus.source.sha256,current:null,read:0,confirmedAt:null};
    if(!state.current||!F.validate(state.current)){
      state.current=nextInSequence(corpus,F,source);
    }
    return state;
  });
}
export async function markSequenceRead(corpus,F,source,expected=null) {
  let changed=false;
  const next=await change('dispositivo',SEQUENCE_KEY,old=>{
    const state=old&&old.source===corpus.source.sha256?old:{source:corpus.source.sha256,current:nextInSequence(corpus,F,source),read:0};
    if(!state.current||!F.validate(state.current))state.current=nextInSequence(corpus,F,source);
    if(!state.current)throw Error('No existen versículos para el origen seleccionado.');
    if(expected&&keyOf(state.current)!==keyOf(expected))return state;
    state.current=nextInSequence(corpus,F,source,state.current);
    state.read=(state.read||0)+1;
    state.confirmedAt=new Date().toISOString();
    changed=true;
    return state;
  });
  return {...next,changed};
}
export async function currentSequence(){return read('dispositivo',SEQUENCE_KEY);}

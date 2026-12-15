// 단어 목록 검사: node reference/check_words.js <words_stageN.json>
const fs=require('fs'),path=require('path');
const f=process.argv[2];const errs=[];
let w;try{w=JSON.parse(fs.readFileSync(f,'utf8'))}catch(e){console.log(f+': JSON 읽기 실패 '+e.message);process.exit(1)}
const st=JSON.parse(fs.readFileSync(path.join(path.dirname(f),'stage'+w.stage+'.json'),'utf8'));
const need=w.stage==1?8:10;const ids=new Set(),words=new Set();
if(!Array.isArray(w.days)||w.days.length!==30)errs.push('days가 30개가 아님: '+(w.days||[]).length);
const norm=s=>s.replace(/[’‘]/g,"'").replace(/[“”]/g,'"').replace(/\s+/g,' ').trim();
(w.days||[]).forEach((d,i)=>{const day=st.days[i];if(!day||day.id!==d.dayId){errs.push(`${i}번째 dayId ${d.dayId} ≠ ${day&&day.id}`);return}
 const text=norm(day.dialogue.lines.map(l=>l.en).join('\n')+'\n'+day.reading.bodyEn);
 if(!Array.isArray(d.words)||d.words.length!==need)errs.push(`${d.dayId} 단어 수 ${(d.words||[]).length} (필요 ${need})`);
 (d.words||[]).forEach(x=>{for(const k of['id','english','ipa','pos','meaningKo','formInText','exampleEn','exampleKo','source','tipKo'])if(typeof x[k]!=='string'||!x[k].trim())errs.push(`${x.id||d.dayId} ${k} 비어 있음`);
  if(!Array.isArray(x.collocations))errs.push(`${x.id} collocations 없음`);
  if(ids.has(x.id))errs.push('id 겹침 '+x.id);ids.add(x.id);
  const k=(x.english||'').toLowerCase();if(words.has(k))errs.push('단어 겹침 '+x.english);words.add(k);
  if(x.exampleEn&&!text.includes(norm(x.exampleEn)))errs.push(`${x.id} 예문이 그날 대화·읽기에 그대로 없음: ${x.exampleEn.slice(0,60)}`);
  if(x.exampleEn&&x.formInText&&!x.exampleEn.toLowerCase().includes(x.formInText.toLowerCase()))errs.push(`${x.id} formInText "${x.formInText}"가 예문에 없음`);
  if(!['dialogue','reading'].includes(x.source))errs.push(`${x.id} source 값 이상`);});});
console.log(`${f}: 오류 ${errs.length}개`);errs.slice(0,30).forEach(e=>console.log(' - '+e));

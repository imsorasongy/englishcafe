// 사용법: node reference/check_content.js app/src/main/assets/content/stage2.json
const fs=require('fs');const f=process.argv[2];const s=JSON.parse(fs.readFileSync(f,'utf8'));
const ref=JSON.parse(fs.readFileSync(__dirname+'/../app/src/main/assets/content/stage1.json','utf8')).days[0];
const errs=[];const ids=new Set(),refs=[];
const keysOf=(o,p='')=>{let r=[];if(Array.isArray(o)){if(o.length&&typeof o[0]==='object')r=r.concat(keysOf(o[0],p+'[]'));}else if(o&&typeof o==='object')for(const k of Object.keys(o)){r.push(p+'.'+k);r=r.concat(keysOf(o[k],p+'.'+k));}return r};
const need=new Set(keysOf(ref));
const walk=(o)=>{if(Array.isArray(o))o.forEach(walk);else if(o&&typeof o==='object'){for(const [k,v] of Object.entries(o)){if(k==='id'&&!('roleKo' in o)){if(ids.has(v))errs.push('id 중복: '+v);ids.add(v)}else if(/Ids?$/.test(k)&&k!=='speakerId'){[].concat(v).forEach(x=>typeof x==='string'&&refs.push(x))}walk(v)}}};
s.days.forEach((d,i)=>{const have=new Set(keysOf(d));for(const k of need)if(!have.has(k)&&!/afterLineIndex/.test(k))errs.push(`${d.id||i}: 빠진 칸 ${k}`);
 const n=d.dialogue.lines.length;let prev=-2;(d.dialogue.questions||[]).forEach((q,j)=>{if(!(q.correctIndex>=0&&q.correctIndex<q.optionsKo.length))errs.push(`${d.id} 질문${j} 정답 번호 틀림`);const a=q.afterLineIndex??-1;if(a<-1||a>=n)errs.push(`${d.id} 질문${j} afterLineIndex 범위 밖`);const aa=a===-1?n:a;if(aa<prev)errs.push(`${d.id} 질문 순서가 대화 순서와 다름`);prev=aa;});
 const sp=new Set(d.dialogue.speakers.map(x=>x.id));d.dialogue.lines.forEach(l=>{if(!sp.has(l.speakerId))errs.push(`${d.id} 없는 화자 ${l.speakerId}`)})});
walk(s);for(const r of refs)if(!ids.has(r)&&!/^s1_/.test(r))errs.push('없는 id 참조: '+r);
console.log(`${f}: ${s.days.length}일, 오류 ${errs.length}개`);console.log([...new Set(errs)].slice(0,40).join('\n'));process.exit(errs.length?1:0);

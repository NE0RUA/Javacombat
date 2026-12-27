import scheduler from '../../server/fsrs.js'
export const fresh=()=>({name:'见习魔导士',avatar:'duck_anya.png',favorite:[],xp:0,mode:'light',motion:true,effects:true,haptic:true,sound:true,progress:{},exams:[],drafts:{},passed:{},practiced:{},read:{},step:1,words:[],last:null,onboarded:false})
export const label={fill:'填空',mcq:'单选',tf:'判断',coding:'编程',short_answer:'简答',code_trace:'读程序',bug_hunt:'挑错'}
export const official=q=>q.type==='tf'?(q.answer?'正确':'错误'):q.answer
export function grade(q,v){
 const norm=s=>String(s??'').normalize('NFKC').toLowerCase().replace(/\s+/g,'')
 const a=norm(v)
 if(!a||q.type==='coding')return false
 if(q.type==='tf')return (q.answer?['t','true','正确','√']:['f','false','错误','×']).includes(a)
 if(q.type==='short_answer')return q.keywords.filter(k=>a.includes(norm(k))).length>=2
 return [q.answer,...(q.acceptedAnswers||[])].some(k=>norm(k)===a)
}
export function record(u,q,right,usedHint=false,now=Date.now()){
 u.progress[q.id]=scheduler.scheduleReview(u.progress[q.id],{correct:right,usedHint},now)
}
export function finish(u,p,qs,now=Date.now()){
 const draft=u.drafts[p.id]
 if(!draft)return
 const wrong=[],manual=[],answers=draft.answers
 for(const q of qs){
  if(q.type==='coding'){manual.push(q.id);continue}
  const ok=grade(q,answers[q.id])
  record(u,q,ok,false,now)
  if(!ok)wrong.push(q.id)
 }
 const total=qs.length-manual.length,right=total-wrong.length
 const result={id:p.id,now,wrong,manual,answers,total,right,score:Math.round(100*right/Math.max(1,total))}
 delete u.drafts[p.id]
 u.exams=[result,...u.exams].slice(0,30)
 u.xp+=5*right
 return result
}
export const radar=(u,qs)=>scheduler.computeRadar(qs,new Map(Object.entries(u.progress)))
export function due(u,qs,now=Date.now()){
 return qs.filter(q=>{const p=u.progress[q.id];return p&&(p.status==='review'||p.next_review_at<=now)})
}
export function unique(qs){
 const keys=new Set()
 return qs.filter(q=>{const k=q.variantGroupId||q.id;if(keys.has(k))return false;keys.add(k);return true})
}
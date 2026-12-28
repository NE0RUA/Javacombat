import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync,existsSync} from 'node:fs'
import {run,initial} from '../web/java.mjs'
import {puzzle} from '../web/world.mjs'
import {grade,finish,fresh,record,due,unique} from '../web/domain.mjs'
const load=name=>JSON.parse(readFileSync(new URL('../../data/'+name+'.json',import.meta.url)))
const courses=load('curriculum'),bank=load('question-bank'),papers=load('papers'),labs=load('labs'),levels=load('arena-levels')
test('1.1 curriculum and offline media',()=>{
 const core=courses.mainline.flatMap(u=>u.cards),all=core.concat(courses.extensions.flatMap(u=>u.cards))
 assert.deepEqual([core.length,all.length,bank.length,papers.length,labs.length,levels.length],[42,48,641,21,38,11])
 for(const id of 'u1-c4 u2-c6 u3-c5 u4-c6 u4-c7 u5-c4 u6-c4 u8-c4 u11-c4 u12-c4'.split(' '))assert.ok(all.some(c=>c.id===id),id)
 for(const q of bank)for(const image of q.images||[])assert.ok(existsSync(new URL('../../data'+image,import.meta.url)),image)
})
test('answer keys and group deduplication',()=>{
 for(const q of bank)assert.equal(grade(q,q.answer),q.type!=='coding',q.id)
 assert.equal(unique(bank).length,new Set(bank.map(q=>q.variantGroupId||q.id)).size)
})
test('all papers survive restoration and award points only once',()=>{
 const index=new Map(bank.map(q=>[q.id,q]))
 for(const p of papers){
  const u=fresh(),qs=p.questionIds.map(id=>index.get(id))
  u.drafts[p.id]={index:2,expires:Date.now()+5000,answers:Object.fromEntries(qs.map(q=>[q.id,q.answer]))}
  const restored=JSON.parse(JSON.stringify(u)),result=finish(restored,p,qs)
  assert.equal(result.score,100,p.id)
  assert.equal(result.manual.length,qs.filter(q=>q.type==='coding').length)
  assert.equal(finish(restored,p,qs),undefined)
  assert.equal(restored.exams.length,1)
  assert.equal(restored.xp,result.right*5)
 }
})
test('missed questions enter review',()=>{
 const u=fresh(),q=bank[0]
 record(u,q,false)
 assert.deepEqual(due(u,bank),[q])
})
test('all reference strategies and completed blocks reach the goals',()=>{
 for(const l of levels){
  const p=puzzle(l)
  const blocks=[p.wrapperPrefix,...p.blocks.map(b=>b.display.replace('____',b.blankAnswer)),p.wrapperSuffix].join('\n')
  for(const code of [l.solutionCode,blocks]){
   const r=run(code,l)
   assert.ok(r.passed,l.id+' '+r.error)
   assert.ok(r.frames.length>1)
  }
 }
})
test('complete console references',()=>{
 const examples=labs.filter(l=>l.mode==='console_oop'&&!l.solutionCode.includes('请根据题干要求'))
 assert.equal(examples.length,29)
 for(const l of examples){
  const r=run(l.solutionCode,null,initial(l));assert.ok(r.passed,l.id+' '+r.error)
  const p=l.parsons
  const assembled=[...(p.wrapperPrefix?[p.wrapperPrefix]:[]),...p.blocks.map(b=>b.blankAnswer!=null&&b.display.includes('____')?b.display.replace('____',String(b.blankAnswer)):b.code),...(p.wrapperSuffix?[p.wrapperSuffix]:[])].join('\n')
  const rp=run(assembled,null,initial(l));assert.ok(rp.passed,'parsons '+l.id+' '+rp.error)
 }
})
test('unbounded loops and invalid division are stopped',()=>{
 const program=s=>run('class Main{ public static void main(String[] args){'+s+'}}')
 assert.match(program('while(true){}').error,/步数/)
 assert.match(program('int n=5/0;').error,/除数/)
 assert.equal(program('System.out.println(9/2);').stdout.trim(),'4')
})
test('arena frames emit tx/ty on attack/kill/unlock/blocked and track vars',()=>{
 const custom={
  id:'test-fx',
  grid:['#####','#SDE#','#G..#','#####'],
  enemies:[{x:3,y:1,hp:2,kind:'guard'}],
  doors:[{x:2,y:1,code:42}]
 }
 const blocked=run('class HeroAction{public static void run(Hero hero){hero.moveRight();}}',custom)
 assert.equal(blocked.passed,false)
 const bf=blocked.frames.find(f=>f.event==='blocked')
 assert.ok(bf,'expected blocked frame')
 assert.equal(bf.tx,2);assert.equal(bf.ty,1)
 const combat=run('class HeroAction{public static void run(Hero hero){hero.logVar("step",1);hero.unlockDoor(42);hero.moveRight();hero.attack("right");hero.attack("right");hero.moveDown();hero.moveLeft();}}',custom)
 assert.equal(combat.passed,true,combat.error)
 const vf=combat.frames.find(f=>f.event==='var')
 assert.equal(vf.vars.step,'1')
 const uf=combat.frames.find(f=>f.event==='unlock')
 assert.equal(uf.tx,2);assert.equal(uf.ty,1)
 const af=combat.frames.find(f=>f.event==='attack')
 assert.equal(af.tx,3);assert.equal(af.ty,1)
 const kf=combat.frames.find(f=>f.event==='kill')
 assert.equal(kf.tx,3);assert.equal(kf.ty,1)
 assert.equal(kf.vars.step,'1')
})
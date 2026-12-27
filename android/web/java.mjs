import {board} from './world.mjs'
// Small teaching interpreter. Only local maps, explicit built-ins and board actions are addressable.
const lex=/\s+|\/\/[^\n]*|\/\*[\s\S]*?\*\/|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])'|[a-zA-Z_$\u4e00-\u9fff][\w$\u4e00-\u9fff]*|\d+(?:\.\d+)?|->|==|!=|<=|>=|\+\+|--|&&|\|\||[-+*]=|./gu
const precedence=new Map(['||','&&','== !=','< > <= >=','+ -','* / %'].flatMap((v,i)=>v.split(' ').map(k=>[k,i+1])))
const cell=(map,key)=>({get:()=>map.get(key),set:v=>{map.set(key,v);return v}})
const val=v=>({get:()=>v})
const limit=v=>{if(typeof v==='string'&&v.length>4096)throw Error('字符串过长');return v}
function calc(op,a,b){
 if((op==='/'||op==='%')&&b===0)throw Error('除数不能为零')
 if(Array.isArray(a)||Array.isArray(b))throw Error('请通过下标访问数组')
 switch(op){
  case '+':return limit(a+b)
  case '-':return a-b
  case '*':return a*b
  case '/':return Number.isInteger(a)&&Number.isInteger(b)?Math.trunc(a/b):a/b
  case '%':return a%b
  case '>':return a>b
  case '<':return a<b
  case '>=':return a>=b
  case '<=':return a<=b
  case '==':return a===b
  case '!=':return a!==b
  default:return b
 }
}
export const initial=l=>({'lab-2-3':'1 5','lab-5-2':'admin admin','lab-6-2':'2 4 6 8 10'})[l.id]||l.stdin||''
export function run(code,l,input=''){
 const arena=l?board(l):null,frames=arena?.frames||[],classes=new Map(),tokens=[]
 const env=new Map(['System','Math','List','Integer','DateTimeFormatter','LocalDateTime'].map(k=>[k,Symbol(k)]))
 const hero=Symbol(),output=Symbol(),scanner=Symbol(),random=Symbol(),exit=Symbol(),raised=Symbol()
 const words=input.slice(0,24000).trim().split(/\s+/).filter(Boolean)
 let budget=60000,depth=0,allocated=0,line=1,i=0,stdout='',entry
 function tick(){if(--budget<0)throw Error('超过执行步数上限，请检查循环')}
 function allocate(n){if(!Number.isInteger(n)||n<0||n>4096||(allocated+=n)>32000)throw Error('数组长度超限')}
 function make(type,args){
  if(type==='Scanner')return scanner
  if(type==='ArrayList')return Array.isArray(args[0])?[...args[0]]:[]
  if(type==='HashMap')return new Map()
  if(type==='Random')return random
  if(type==='StringBuffer'||type==='StringBuilder')return {buffer:''}
  if(!classes.has(type))throw Error('暂不支持 '+type)
  const self={type,fields:new Map()}
  const cls=classes.get(type)
  if(cls.record){cls.record.forEach((n,k)=>self.fields.set(n,args[k]));return self}
  for(let c=cls;c;c=classes.get(c.parent)){
   tick();for(const f of c.fields)f({local:self.fields,self,owner:c.name})
  }
  if(cls.methods.has(type+'/'+args.length)||args.length)call(self,type,args)
  return self
 }
 function display(x){
  if(Array.isArray(x))return '[数组]'
  if(x instanceof Map)return limit('{'+[...x].map(([k,v])=>k+'='+v).join(', ')+'}')
  if(classes.get(x?.type)?.methods.has('toString/0'))return String(call(x,'toString',[]))
  return String(x)
 }
 function call(obj,m,args,owner=obj?.type){
  tick()
  const [a,b]=args
  if(obj===output&&['print','println','printf'].includes(m)){
   if(m==='printf'){
    let n=1
    stdout+=a.replace(/%(\.\d{1,2})?[fdsn%]/g,t=>{
     if(t==='%n')return '\n'
     if(t==='%%')return '%'
     const v=args[n++];return t.endsWith('f')?Number(v).toFixed(t==='%f'?6:Number(t.slice(2,-1))):display(v)
    })
   }else stdout+=args.map(display).join(' ')+(m==='println'?'\n':'')
   if(stdout.length>8192)throw Error('输出过长')
   return
  }
  if(obj===hero){arena.action(m,args);if(m==='summon')call(a,'skill',[hero]);return}
  if(obj===scanner){
   if(m==='close')return
   if(!words.length)throw Error('请补充标准输入')
   const v=words.shift()
   if(m==='next'||m==='nextLine')return v
   if(['nextInt','nextDouble'].includes(m)&&Number.isFinite(+v))return Number(v)
   throw Error('输入格式有误')
  }
  if(obj===env.get('System')&&m==='exit'&&!l&&a===0)throw exit
  if(obj===env.get('List')&&m==='of')return args
  if(obj===env.get('Integer')&&['parseInt','valueOf'].includes(m))return Number(a)
  if(obj===env.get('Math')){
   if(m==='addExact')return calc('+',a,b)
   if(['min','max','abs','pow','sqrt','floor','ceil','round'].includes(m))return Math[m](...args)
  }
  if(obj===env.get('DateTimeFormatter')&&m==='ofPattern')return a
  if(obj===env.get('LocalDateTime')&&m==='now')return new Date()
  if(obj instanceof Date&&m==='format'&&a==='yyyy/MM/dd HH:mm:ss'){
   const fmt=x=>String(x).padStart(2,'0')
   return [obj.getFullYear(),obj.getMonth()+1,obj.getDate()].map(fmt).join('/')+' '+[obj.getHours(),obj.getMinutes(),obj.getSeconds()].map(fmt).join(':')
  }
  if(obj===random&&m==='nextInt'&&a>0)return Math.floor(Math.random()*a)
  if(typeof obj?.buffer==='string'){
   if(m==='append'){obj.buffer=limit(obj.buffer+display(a));return obj}
   if(m==='toString')return obj.buffer
  }
  if(obj instanceof Map){
   if(m==='put'&&obj.size<512&&args.every(x=>['number','string','boolean'].includes(typeof x))){obj.set(a,b);return}
   if(m==='get'||m==='getOrDefault')return obj.get(a)??b
  }
  if(typeof obj==='string'){
   if(m==='equals')return obj===a
   if(m==='length')return obj.length
   if(m==='contains')return obj.includes(a)
   if(m==='toCharArray'){allocate(obj.length);return obj.split('')}
   if(['charAt','substring','trim','startsWith','endsWith','toUpperCase','toLowerCase'].includes(m))return obj[m](...args)
  }
  if(Array.isArray(obj)){
   if(m==='size')return obj.length
   if(m==='get')return obj[a]
   if(m==='add'&&obj.length<512&&!Array.isArray(a)){obj.push(a);return true}
   if((m==='removeIf'||m==='forEach')&&a?.lambda){
    const left=[]
    for(const v of [...obj]){tick();if(!a.lambda(v))left.push(v)}
    if(m==='removeIf')obj.splice(0,obj.length,...left)
    return
   }
  }
  const sig=m+'/'+args.length
  if(classes.get(owner)?.record?.includes(m))return obj.fields.get(m)
  while(classes.has(owner)&&!classes.get(owner).methods.has(sig)){tick();owner=classes.get(owner).parent}
  if(owner==='Companion'&&m==='Companion'){obj.fields.set('name',a);return}
  const fn=classes.get(owner)?.methods.get(sig)
  if(!fn)throw Error('未找到方法或参数数量不符 '+m)
  if(++depth>32)throw Error('递归层次过深')
  try{return fn.body({local:new Map(fn.params.map((n,k)=>[n,args[k]])),self:obj,owner})?.value}finally{depth--}
 }
 const at=(n=0)=>tokens[i+n]?.s
 function pop(){tick();if(!at())throw Error('代码未写完');line=tokens[i].line;return tokens[i++].s}
 const eat=s=>at()===s&&(pop(),true)
 function need(s){if(!eat(s))throw Error(s===';'?'请在行末加英文分号 ;':'需要 '+s+'，当前为 '+(at()||'结尾'))}
 function list(end,parse){const out=[];if(!eat(end)){do{out.push(parse())}while(eat(','));need(end)}return out}
 function type(){const t=pop();if(eat('<'))list('>',type);while(at()==='['&&at(1)===']'){pop();pop()}return t}
 function primary(){
  const t=pop()
  let f
  if(eat('->')){
   const fn=expr()
   f=e=>val({lambda:v=>fn({...e,local:new Map(e.local).set(t,v)}).get()})
  }else if(t==='('&&classes.has(at())&&at(1)===')'){pop();pop();f=primary()}
  else if(t==='('){f=expr();need(')')}
  else if(t==='{'){const items=list('}',expr);f=e=>{allocate(items.length);return val(items.map(x=>x(e).get()))}}
  else if(t==='new'){
   const name=type()
   if(eat('[')){const size=expr();need(']');f=e=>{const n=size(e).get();allocate(n);return val(Array(n).fill(0))}}
   else{need('(');const args=list(')',expr);f=e=>val(make(name,args.map(a=>a(e).get())))}
  }else if(['!','-','+','++','--'].includes(t)){
   const part=primary();f=e=>{const r=part(e),v=r.get();return val(t==='!'?!v:t==='-'?-v:t==='+'?+v:r.set(v+(t==='++'?1:-1)))}
  }else if(t.startsWith('"')||t.startsWith("'")){
   const x=t.startsWith('"')?JSON.parse(t):t.slice(1,-1).replace("\\'","'");f=()=>val(x)
  }else if(/^\d/.test(t))f=()=>val(Number(t))
  else if(['null','true','false'].includes(t))f=()=>val(t==='null'?null:t==='true')
  else if(eat('(')){
   const args=list(')',expr)
   f=e=>{
    const parent=classes.get(e.owner)?.parent
    if(t==='super'&&(!parent||parent==='Exception'))return val(null)
    return val(call(e.self,t==='super'?parent:t,args.map(x=>x(e).get()),t==='super'?parent:e.self.type))
   }
  }else f=e=>{
   if(t==='this')return val(e.self)
   if(t==='super')return val({base:classes.get(e.owner)?.parent})
   if(e.local.has(t))return cell(e.local,t)
   if(e.self.fields.has(t))return cell(e.self.fields,t)
   if(env.has(t))return val(env.get(t))
   if(classes.has(t))return val({type:t,fields:new Map()})
   throw Error('暂不支持或无法识别 '+t)
  }
  while(true){
   const prev=f
   if(eat('.')){
    const k=pop()
    if(eat('(')){
     const args=list(')',expr)
     f=e=>{const obj=prev(e).get(),a=args.map(x=>x(e).get());return val(obj?.base?call(e.self,k,a,obj.base):call(obj,k,a))}
    }else f=e=>{
     const obj=prev(e).get()
     if(obj===env.get('System')&&['out','in'].includes(k))return val(k==='out'?output:scanner)
     if(obj===env.get('Math')&&k==='PI')return val(Math.PI)
     if(Array.isArray(obj)&&k==='length')return val(obj.length)
     if(obj?.fields?.has(k))return cell(obj.fields,k)
     throw Error('未知属性 '+k)
    }
   }else if(eat('[')){
    const index=expr();need(']')
    f=e=>{
     const a=prev(e).get(),k=index(e).get()
     if(!Array.isArray(a)||!Number.isInteger(k)||k<0||k>=a.length)throw Error('数组越界')
     return {get:()=>a[k],set:v=>{if(Array.isArray(v))throw Error('不能嵌套赋值');return a[k]=v}}
    }
   }else if(['++','--'].includes(at())){
    const d=pop()==='++'?1:-1
    f=e=>{const r=prev(e),v=r.get();r.set(typeof v==='string'?String.fromCharCode(v.charCodeAt(0)+d):v+d);return val(v)}
   }else break
  }
  return f
 }
 function expr(min=0){
  let f=primary()
  while((precedence.get(at())||0)>min){
   const left=f,op=pop(),right=expr(precedence.get(op))
   f=e=>{
    const a=left(e).get()
    if((op==='&&'&&!a)||(op==='||'&&a))return val(a)
    const b=right(e).get()
    return val(calc(op,a instanceof Map?display(a):a,b instanceof Map?display(b):b))
   }
  }
  if(!min&&['=','+=','-=','*='].includes(at())){
   const left=f,op=pop(),right=expr()
   f=e=>{const r=left(e),v=right(e).get();return val(r.set(op==='='?v:calc(op[0],r.get(),v)))}
  }
  return f
 }
 function declare(t,first){
  const fields=[]
  let key=first
  while(true){
   const n=key,init=eat('=')?expr():null
   fields.push(e=>e.local.set(n,init?init(e).get():t==='int'?0:null))
   if(!eat(','))break
   key=pop()
  }
  need(';')
  return e=>{for(const f of fields)f(e)}
 }
 function block(){
  need('{');const body=[]
  while(!eat('}'))body.push(statement())
  return e=>{for(const f of body){tick();const signal=f(e);if(signal)return signal}}
 }
 function statement(){
  const pos=tokens[i]?.line
  if(at()==='{')return block()
  if(eat(';'))return ()=>{}
  if(eat('return')){const f=at()===';'?null:expr();need(';');return e=>({value:f?.(e).get()})}
  if(eat('break')){need(';');return ()=>({stop:true})}
  if(eat('continue')){need(';');return ()=>({skip:true})}
  if(eat('throw')){const obj=expr();need(';');return e=>{const value=obj(e).get();throw {[raised]:true,value,message:value?.type}}}
  if(eat('try')){
   const body=block();need('catch');need('(');const t=type(),n=pop();need(')');const handler=block()
   return e=>{try{return body(e)}catch(err){if(!err[raised]||t!=='Exception'&&t!==err.value?.type)throw err;e.local.set(n,err.value);return handler(e)}}
  }
  if(eat('if')){
   need('(');const test=expr();need(')');const yes=statement(),no=eat('else')?statement():null
   return e=>test(e).get()?yes(e):no?.(e)
  }
  if(at()==='for'||at()==='while'){
   const isFor=pop()==='for';need('(')
   if(isFor&&at(2)===':'){
    type();const n=pop();need(':');const src=expr();need(')');const body=statement()
    return e=>{for(const item of src(e).get()){tick();e.local.set(n,item);const sig=body(e);if(sig&&!sig.skip)return sig.stop?undefined:sig}}
   }
   const init=isFor?statement():null,test=at()===';'?()=>val(true):expr()
   if(isFor)need(';')
   const inc=isFor&&at()!==')'?expr():null
   need(')');const body=statement()
   return e=>{
    init?.(e)
    while(test(e).get()){
     tick();const sig=body(e)
     if(sig&&!sig.skip)return sig.stop?undefined:sig
     inc?.(e)
    }
   }
  }
  eat('final')
  if(/^[a-zA-Z_$]/.test(at()||'')&&(/^[a-zA-Z_$]/.test(at(1)||'')||at(1)==='['&&at(2)===']'||['List','HashMap','ArrayList'].includes(at())&&at(1)==='<'))return declare(type(),pop())
  const f=expr();need(';')
  return e=>{line=pos;f(e)}
 }
 try{
  if(code.length>24000)throw Error('请将代码缩短至 24000 字符以内')
  for(const m of code.matchAll(lex)){
   const s=m[0]
   if(!/^\s|^\/[/*]/.test(s))tokens.push({s,line})
   line+=s.split('\n').length-1
  }
  const modifiers=()=>{while(['static','final','public','private','protected','abstract'].includes(at()))pop()}
  while(at()){
   if(eat('import')||eat('package')){while(!eat(';'))pop();continue}
   modifiers()
   const record=eat('record')
   if(!record&&!eat('interface'))need('class')
   const name=pop(),c={name,fields:[],methods:new Map(),parent:eat('extends')?pop():null}
   classes.set(name,c)
   if(record){need('(');c.record=list(')',()=>{type();return pop()})}
   if(eat('implements')){do{pop()}while(eat(','))}
   need('{')
   while(!eat('}')){
    if(eat('@'))need('Override')
    modifiers()
    const t=type(),m=at()==='('?t:pop()
    if(!eat('(')){c.fields.push(declare(t,m));continue}
    const params=list(')',()=>{type();return pop()})
    if(eat('throws'))pop()
    if(eat(';'))continue
    c.methods.set(m+'/'+params.length,{params,body:block()})
    if(l?name==='HeroAction'&&m==='run':m==='main')entry=name
   }
  }
  if(!entry)throw Error(l?'请保留 HeroAction.run(Hero hero)':'请保留 main(String[] args) 入口')
  call(l?make(entry,[]):{type:entry,fields:new Map()},l?'run':'main',[l?hero:[]])
  const error=arena?.goal()||(l?.id==='arena-1-1'&&!stdout.trim()?'请输出欢迎语':'')
  return {passed:!error,error,stdout,frames}
 }catch(e){
  if(e===exit)return {passed:true,stdout,frames}
  return {passed:false,stdout,frames,error:'第 '+line+' 行附近 · '+(e.message||'暂不支持此语法')}
 }
}
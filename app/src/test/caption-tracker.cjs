const vm=require("vm"),fs=require("fs"),assert=require("assert");
for(const mode of ["row","success","pause","waiting","seeking","pagehide","nav","unavailable","unconfirmed"]){
const messages=[],handlers={},timers=new Map();let id=0,tick,clicks=0,opens=0;
const port={postMessage:s=>messages.push(JSON.parse(s))};
const attrs={getClientRects:()=>[1],closest:()=>null,getAttribute:()=>null,style:{}};
const items=["Feliratok: angol","Auto-translate","Magyar"].map((textContent,i)=>({...attrs,textContent,click(){clicks++;if(i===2&&mode==="success")video.textTracks[0].language="hu";}}));
const node={...attrs,textContent:"fixture"};const container={isConnected:true,querySelectorAll:()=>[node]};
const root={contains:()=>true,querySelector:s=>s.includes("window-container")?container:null,querySelectorAll:s=>s.includes("settings")?[{...attrs,click(){opens++}}]:[]};
const video={...attrs,volume:.8,tagName:"VIDEO",closest:s=>s.includes("ytm-player")?root:null,isConnected:true,readyState:4,currentTime:3,textTracks:[{mode:mode==="row"?"disabled":"showing",language:"en"}]};
const row={...attrs,textContent:"Subtitles/CC: Hungarian"};
const sheet={...attrs,querySelectorAll:()=>mode==="unavailable"||!opens?[]:mode==="row"&&clicks===3?[row]:[items[clicks]].filter(Boolean)};
const window={TVBroCaptionPort:port,getComputedStyle:()=>({}),addEventListener:(k,f)=>handlers[k]=f};window.top=window;
const document={addEventListener:(k,f)=>handlers[k]=f,querySelectorAll:s=>s==="video"?[video]:[sheet]};
vm.runInNewContext(fs.readFileSync(process.argv[2],"utf8"),{window,document,documentId:6,location:{hostname:"m.youtube.com",href:"fixture"},performance:{now:()=>1},MutationObserver:class{observe(){}disconnect(){}},requestAnimationFrame:f=>f(),setInterval:f=>tick=f,setTimeout:f=>{timers.set(++id,f);return id},clearTimeout:i=>timers.delete(i)});
const step=()=>{const t=timers.entries().next().value;if(t){timers.delete(t[0]);t[1]()}};
port.onmessage({data:"6"});step();step();step();
if(mode==="nav")handlers["yt-navigate-start"]();else if(handlers[mode])handlers[mode]({target:video});
for(let i=0;i<12;i++)step();
if(mode==="row"){opens=0;node.textContent="second";tick();}
const cues=messages.filter(e=>e[2]==="cue"&&e[3]).length;
const status=messages.filter(e=>e[2]==="status").pop()?.[3];
console.log({mode,clicks,cues,status});
if(mode==="row"){assert.equal(cues,2);video.textTracks[0].mode="showing";node.textContent="third";tick();assert.equal(messages.filter(e=>e[2]==="cue"&&e[3]).length,2);assert.equal(messages.filter(e=>e[2]==="status").pop()[3],"unverified")}
else if(mode==="success"){assert.equal(cues,1);window.TVBroCaptions.mixOriginal(75);assert(Math.abs(video.volume-.6)<.001);handlers.pause({target:video});assert.equal(video.volume,.8)}
else if(mode==="unavailable"||mode==="unconfirmed")assert.equal(status,"translation_unavailable");
else {assert.equal(clicks,2);assert.equal(cues,0)}
}

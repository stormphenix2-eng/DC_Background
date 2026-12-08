const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:1400,height:1000},deviceScaleFactor:2});
await p.goto('file://'+__dirname+'/mock.html');const els=await p.$$('body>div');const n=['1_startbildschirm','2_suche_stift','3_app_raster','4_feinpositionierung','5_gesten','6_tablet_start','7_tablet_raster'];
for(let i=0;i<els.length;i++)await els[i].screenshot({path:__dirname+'/'+n[i]+'.png'});await b.close()})();

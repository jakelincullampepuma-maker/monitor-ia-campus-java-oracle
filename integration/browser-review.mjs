// Run against the TEST-only DemoWebApplication and a closed preparation backend.
// Supply a separately installed playwright-core; no npm dependency is added to production.
import fs from 'node:fs/promises';
import path from 'node:path';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
const options=Object.fromEntries(Array.from({length:(process.argv.length-2)/2},(_,i)=>[process.argv[2+i*2].replace(/^--/,''),process.argv[3+i*2]]));
for(const key of ['web','backend','playwright','browser','out'])assert.ok(options[key],`Missing --${key}`);
for(const key of ['web','backend']){const url=new URL(options[key]);assert.equal(url.protocol,'http:');assert.equal(url.hostname,'127.0.0.1');assert.equal(url.pathname,'/');assert.equal(url.username,'');assert.equal(url.password,'');assert.equal(url.search,'');}
const {chromium}=await import(pathToFileURL(path.resolve(options.playwright)).href);
await fs.mkdir(options.out,{recursive:true});
const started=new Date().toISOString();const checks=[];const errors=[];const captures=[];
const browser=await chromium.launch({executablePath:options.browser,headless:true,args:['--disable-gpu','--disable-background-timer-throttling','--disable-renderer-backgrounding']});
const context=await browser.newContext({viewport:{width:1440,height:1000},deviceScaleFactor:1});
const page=await context.newPage();page.on('pageerror',error=>errors.push(error.message));
const origin=options.web.replace(/\/$/,'');
const record=(name,source='DEMO local')=>{checks.push({name,passed:true,source});console.log('OK '+name);};
const wait=async()=>{await page.evaluate(()=>document.fonts.ready);};
async function capture(name){await wait();await page.screenshot({path:path.join(options.out,name+'.png'),fullPage:true,animations:'disabled',timeout:60000});captures.push(name+'.png');console.log('CAPTURE '+name);}
async function usable(name){
 await page.waitForFunction(()=>Array.from(document.images).every(image=>image.complete),null,{timeout:15000});
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1),false,`Horizontal overflow: ${name}`);
 assert.deepEqual(await page.locator('img').evaluateAll(nodes=>nodes.filter(n=>!n.complete||!n.naturalWidth).map(n=>n.getAttribute('src'))),[],`Broken images: ${name}`);
 record(name);
}
async function preview(route,heading){
 await page.goto(origin+route,{waitUntil:'networkidle'});await page.getByRole('heading',{name:heading,exact:true}).first().waitFor();
 await page.getByText('ENTORNO DEMO',{exact:true}).waitFor();await usable(route);
}
async function login(identifier='synthetic.student',password='synthetic'){
 await page.locator('#academic-identifier input').fill(identifier);await page.locator('#academic-password input').fill(password);
 await page.locator('#academic-login').click();
}
try {
 const status=await context.request.get(options.backend+'api/v1/status');assert.equal(status.status(),200);
 const body=await status.json();assert.equal(body.academicEnabled,false);assert.equal(body.modelsEnabled,false);assert.equal(body.biometricsEnabled,false);
 assert.ok([401,403].includes((await context.request.post(options.backend+'api/v1/auth/login',{data:{}})).status()));
 assert.ok([401,403].includes((await context.request.get(options.backend+'api/v1/me/cursos')).status()));
 record('Backend de preparación: status disponible, login y cursos cerrados','backend I1 sin Oracle');
 await page.goto(origin+'/',{waitUntil:'networkidle'});
 assert.equal(await page.locator('input:enabled').count(),0);await usable('Login visual sin captura de credenciales');await capture('login-visual-desktop');
 await page.getByRole('button',{name:'Explorar · Estudiante',exact:true}).click();
 await page.getByRole('heading',{name:'¡Hola, Alex! Bienvenido nuevamente.',exact:true}).waitFor();
 await page.getByText('ENTORNO DEMO',{exact:true}).waitFor();await usable('Dashboard Figma');await capture('dashboard-desktop');
 await preview('/preview/student/cursos','Mis cursos');await capture('cursos-preview-desktop');
 await preview('/preview/student/notas','Mis calificaciones');await capture('notas-preview-desktop');
 await preview('/preview/student/asistencia','Mi asistencia');await capture('asistencia-preview-desktop');
 await page.setViewportSize({width:390,height:844});
 await preview('/preview/student/cursos','Mis cursos');await capture('cursos-preview-mobile');
 await page.getByRole('button',{name:'Abrir menú',exact:true}).click();await capture('menu-mobile');
 await page.getByRole('navigation',{name:'Navegación de demostración'}).getByRole('button',{name:'Mis calificaciones',exact:true}).click();
 await page.getByRole('heading',{name:'Mis calificaciones',exact:true}).waitFor();await usable('Menú móvil y notas');await capture('notas-preview-mobile');
 await preview('/preview/student/asistencia','Mi asistencia');await capture('asistencia-preview-mobile');
 await preview('/preview/teacher/inicio','Buenos días, María.');await capture('dashboard-docente-mobile');
 await page.goto(origin+'/',{waitUntil:'networkidle'});await usable('Login visual móvil');await capture('login-visual-mobile');
 await page.setViewportSize({width:1440,height:1000});
 await page.goto(origin+'/demo-academico',{waitUntil:'networkidle'});await page.locator('#academic-identifier').waitFor();
 await page.getByText('DEMO HTTP · SOLO DATOS SINTÉTICOS',{exact:true}).waitFor();await usable('Login de fixtures');await capture('login-http-desktop');
 await login('synthetic.student','wrong');await page.waitForFunction(()=>!document.querySelector('#academic-password input')?.value);
 assert.equal(await page.locator('.academic-course').count(),0);record('Contraseña sintética incorrecta: sin datos','DEMO HTTP');
 await login();await page.locator('#academic-course-11').waitFor();assert.equal(await page.locator('#academic-password').isVisible(),false);
 await usable('Cursos HTTP escritorio');await capture('cursos-http-desktop');
 await page.getByRole('button',{name:'Notas de SYN-11',exact:true}).click();await page.getByText('Sin nota',{exact:true}).waitFor();
 await page.getByText('15.50',{exact:true}).waitFor();assert.equal(await page.getByText('Evaluación 22',{exact:true}).count(),0);
 await usable('Notas HTTP sin publicación inventada');await capture('notas-http-desktop');
 await page.locator('#academic-courses').click();await page.getByRole('button',{name:'Asistencia de SYN-11',exact:true}).click();
 await page.getByText('TARDE',{exact:true}).waitFor();await page.getByText('TARDANZA',{exact:true}).waitFor();await capture('asistencia-http-desktop');record('Estados TARDE y TARDANZA separados','DEMO HTTP');
 await page.setViewportSize({width:390,height:844});await usable('Asistencia HTTP móvil');await capture('asistencia-http-mobile');
 await page.locator('#academic-courses').click();await page.locator('#academic-course-11').waitFor();await usable('Cursos HTTP móvil');await capture('cursos-http-mobile');
 await page.getByRole('button',{name:'Notas de SYN-11',exact:true}).click();await page.getByText('Sin nota',{exact:true}).waitFor();await usable('Notas HTTP móvil');await capture('notas-http-mobile');
 await page.locator('#academic-logout').click();await page.locator('#academic-identifier input').waitFor();assert.equal(await page.locator('#academic-identifier input').inputValue(),'');
 assert.equal(await page.locator('.academic-record').count(),0);await usable('Cierre de sesión y login HTTP móvil');await capture('login-http-mobile');
 await page.setViewportSize({width:1440,height:1000});await login('synthetic.teacher');await page.locator('#academic-course-11').waitFor();
 await page.locator('#academic-student-target input').fill('72');await page.getByRole('button',{name:'Notas de SYN-11',exact:true}).click();
 assert.equal(await page.locator('.academic-record').count(),0);await page.locator('#academic-message').filter({hasText:/permiso|autoriz|acceso/i}).waitFor();record('Destino docente no autorizado denegado','DEMO HTTP');
 await page.locator('#academic-courses').click();await page.locator('#academic-student-target input').fill('71');
 await page.getByRole('button',{name:'Notas de SYN-11',exact:true}).click();await page.getByText('Sin nota',{exact:true}).waitFor();await capture('notas-docente-http-desktop');record('Destino docente autorizado','DEMO HTTP');
 const storage=await page.evaluate(()=>({local:Object.keys(localStorage),session:Object.keys(sessionStorage)}));
 assert.equal(storage.local.some(key=>/token|password/i.test(key)),false);assert.equal(storage.session.some(key=>/token|password/i.test(key)),false);
 assert.equal(await page.locator('body').innerText().then(text=>text.includes('access_token')),false);record('Token no visible ni almacenado por el cliente web','DEMO HTTP');
 await page.locator('#academic-logout').click();assert.deepEqual(errors,[]);record('Sin errores JavaScript');
}catch(error){errors.push(error.message);await capture('failure').catch(()=>{});process.exitCode=1;}
finally{
 await fs.writeFile(path.join(options.out,'browser-results.json'),JSON.stringify({started,ended:new Date().toISOString(),completed:!process.exitCode,checks,errors,captures,oracleInvoked:false,browser:'Microsoft Edge / Playwright',viewports:[{width:1440,height:1000},{width:390,height:844}]},null,2));
 await browser.close();console.log(JSON.stringify({passed:checks.length,errors,captures:captures.length}));
}

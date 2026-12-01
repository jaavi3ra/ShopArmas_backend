
const { spawn, execFileSync } = require("node:child_process");
const { randomBytes } = require("node:crypto");
const fs = require("node:fs");
const net = require("node:net");
const http = require("node:http");
const path = require("node:path");
const os = require("node:os");
const backend = path.resolve(__dirname, "..");
const frontendRecuperado = path.resolve(backend, "../ShopArmasV2-recuperacion");
const frontend = fs.existsSync(frontendRecuperado) ? frontendRecuperado : path.resolve(backend, "../ShopArmasV2");
const java = "C:/Program Files/Java/jdk-21/bin/java.exe";
const edge = "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe";
const docker = "C:/Program Files/Docker/Docker/resources/bin/docker.exe";
const nonce = randomBytes(8).toString("hex");
const db = "shoparmas_it_" + process.env.SHOPARMAS_IT_RUN;
const user = process.env.SHOPARMAS_IT_USER;
const dbPass = process.env.SHOPARMAS_IT_PASSWORD;
const password = "Prueba-" + randomBytes(18).toString("hex") + "9a";
const email = nonce + "@example.com";
const userName = "Cuenta prueba JWT";
const jwt = process.env.SHOPARMAS_IT_JWT;
const key = "shoparmas.accessToken";
const baseEnv = Object.fromEntries(["SystemRoot","WINDIR","USERPROFILE","TEMP","TMP","LOCALAPPDATA","APPDATA","ComSpec"].filter(k => process.env[k]).map(k => [k, process.env[k]]));
const sleep = (n) => new Promise(r => setTimeout(r,n));
const children = [];
const secrets = [password, dbPass, jwt].filter(Boolean);
const container = process.env.SHOPARMAS_IT_CONTAINER;
let profileDir, almacen, proveedor, ws, serverLog = "";
function check(ok, label) {
  if (!ok) throw new Error(label);
  console.log("PASS " + label);
}
function d(args, env = {}) {
  return execFileSync(docker, ["--context","desktop-linux",...args], {
    env: { ...baseEnv, ...env }, encoding:"utf8", timeout: 15000, stdio: ["ignore","pipe","pipe"]
  }).trim();
}
function child(command,args,cwd,env = {},capture = false) {
  const p = spawn(command,args,{cwd, env:{...baseEnv,...env},windowsHide:true,stdio:["ignore","pipe","pipe"]});
  children.push(p);
  const consume = data => { if (capture) serverLog = (serverLog + data).slice(-50000); };
  p.stdout.on("data", consume);
  p.stderr.on("data", consume);
  p.on("error", error => { serverLog += error.message; });
  return p;
}
async function wait(fn, label, max = 12000) {
  const end = Date.now()+max;
  while (Date.now()<end) {
    try { const value = await fn(); if (value) return value; } catch {}
    await sleep(120);
  }
  throw new Error(label);
}
async function port() {
  const s = net.createServer();
  await new Promise(resolve => s.listen(0,"127.0.0.1",resolve));
  const p = s.address().port;
  await new Promise(resolve => s.close(resolve));
  return p;
}
const pending = new Map();
let seq = 0;
function send(method, params={}) {
  const id=++seq;
  return new Promise((resolve,reject)=>{
    const timer=setTimeout(()=>{pending.delete(id);reject(new Error("CDP timeout "+method));},8000);
    pending.set(id,{resolve,reject,timer});
    ws.send(JSON.stringify({id,method,params}));
  });
}
async function evaluate(expression) {
  const result=await send("Runtime.evaluate",{expression,returnByValue:true,awaitPromise:true});
  if(result.exceptionDetails) throw new Error("Excepción de evaluación en navegador");
  return result.result.value;
}
function encoded(fn,...args) { return "(" + fn.toString() + ")(..." + JSON.stringify(args) + ")"; }
async function has(text) {
  return wait(()=>evaluate("document.body?.textContent.toUpperCase().includes("+JSON.stringify(text.toUpperCase())+")"),"No apareció: "+text);
}
async function readyPath(p, text) {
  await wait(()=>evaluate("location.pathname === "+JSON.stringify(p)),"No llegó a "+p);
  await has(text);
}
async function go(site,p) { await send("Page.navigate",{url:site+p}); }
async function click(text) {
  await wait(()=>evaluate(encoded(t=>[...document.querySelectorAll('button')].some(b=>b.textContent.trim()===t&&!b.disabled),text)),"Botón no disponible: "+text);
  const ok = await evaluate(encoded(t=>{
    const b=[...document.querySelectorAll("button")].find(x=>x.textContent.trim()===t&&!x.disabled);
    if (!b || b.disabled) return false;
    b.click();
    return true;
  },text));
  if (!ok) throw new Error("Botón no disponible: "+text);
}
async function fill(selector,value) {
  await wait(()=>evaluate("!!document.querySelector("+JSON.stringify(selector)+")"),"Campo no disponible: "+selector);
  const result=await evaluate(encoded((s,v)=>{
    const input=document.querySelector(s);
    if(!input) return false;
    Object.getOwnPropertyDescriptor(Object.getPrototypeOf(input),"value").set.call(input,v);
    input.dispatchEvent(new Event(input.tagName==="SELECT"?"change":"input",{bubbles:true}));
    return true;
  },selector,value));
  if(!result) throw new Error("Campo no disponible: "+selector);
}
async function run() {
  check(d(["context","inspect","desktop-linux","--format","{{.Endpoints.docker.Host}}"])==="npipe:////./pipe/dockerDesktopLinuxEngine","Docker Desktop local");
  const bport=await port();
  let fport=await port();
  while(fport===bport) fport=await port();
  const api="http://127.0.0.1:"+bport;
  const site="http://127.0.0.1:"+fport;
  const portPg=process.env.SHOPARMAS_IT_PORT;
  const runId=process.env.SHOPARMAS_IT_RUN;
  if (!/^[a-f0-9]{64}$/.test(container) || !/^[a-f0-9]{32}$/.test(runId) ||
      !/^\d{1,5}$/.test(portPg) || !dbPass || !jwt || !user) throw new Error("Requiere el harness PostgreSQL");
  const info=JSON.parse(d(["inspect",container]))[0];
  const binding=info.NetworkSettings.Ports["5432/tcp"];
  check(info.Id===container && info.Config.Labels["com.shoparmas.postgres-it"]===runId &&
      binding.length===1 && binding[0].HostIp==="127.0.0.1" && binding[0].HostPort===portPg &&
      info.HostConfig.Tmpfs["/var/lib/postgresql/data"],"Contenedor temporal del harness verificado");
  const jdbc="jdbc:postgresql://127.0.0.1:"+portPg+"/"+db;
  almacen=fs.mkdtempSync(path.join(os.tmpdir(),"shoparmas-e2e-images-"));
  const webp=fs.readFileSync(path.join(frontend,"src/assets/Pistol-GTASA.webp"));
  const bmp=Buffer.alloc(58);
  bmp.write("BM"); bmp.writeUInt32LE(58,2); bmp.writeUInt32LE(54,10);
  bmp.writeUInt32LE(40,14); bmp.writeInt32LE(1,18); bmp.writeInt32LE(1,22);
  bmp.writeUInt16LE(1,26); bmp.writeUInt16LE(24,28); bmp.writeUInt32LE(4,34); bmp[56]=255;
  const pasos=[];
  const urlImgBb="https://imgbb.example.test/producto.webp";
  let rechazarImgBb=false;
  const claveSimulada=randomBytes(16).toString("hex");
  secrets.push(claveSimulada);
  proveedor=http.createServer(async (req,res)=>{
    const pedazos=[];
    for await (const pedazo of req) pedazos.push(pedazo);
    const cuerpo=Buffer.concat(pedazos);
    const ruta=req.method+" "+req.url;
    pasos.push(ruta);
    if(ruta==="POST /1/upload") {
      const formulario=await new Response(cuerpo,{headers:{"Content-Type":req.headers["content-type"]}})
        .formData().catch(()=>null);
      const imagen=formulario?.get("image");
      const multipart=formulario?.get("key")===claveSimulada && imagen instanceof Blob
        && imagen.name==="imagen.webp" && imagen.type==="image/webp"
        && Buffer.from(await imagen.arrayBuffer()).equals(webp);
      const aceptar=multipart && !rechazarImgBb;
      res.writeHead(aceptar?200:422,{"Content-Type":"application/json"});
      res.end(JSON.stringify(aceptar?{success:true,data:{url:urlImgBb}}:{success:false}));
      return;
    }
    res.writeHead(404).end();
  });
  await new Promise(resolve=>proveedor.listen(0,"127.0.0.1",resolve));
  const server=child(java,["-jar",path.join(backend,"target/gta-0.0.1-SNAPSHOT.jar"),"--spring.config.location=classpath:/application.yaml","--spring.profiles.active=test","--server.address=127.0.0.1","--server.port="+bport],backend,
    {TEST_DB_URL:jdbc,TEST_DB_USERNAME:user,TEST_DB_PASSWORD:dbPass,JWT_SECRET:jwt,JWT_ISSUER:"shoparmas-e2e",JWT_AUDIENCE:"shoparmas-e2e",SHOPARMAS_CATALOG_CORS_ORIGINS:site,
      SHOPARMAS_IMAGES_CONVERTIO_URL:"http://127.0.0.1:"+proveedor.address().port,
      IMAGE_STORAGE_PATH:almacen,
      SHOPARMAS_IMAGES_IMGBB_URL:"http://127.0.0.1:"+proveedor.address().port, IMGBB_API_KEY:claveSimulada},true);
  child(process.execPath,["--input-type=module","-e","import {createServer} from 'vite'; const s=await createServer({envDir:false,server:{host:'127.0.0.1',port:"+fport+",strictPort:true}});await s.listen();"],frontend,{VITE_API_BASE_URL:api},true);
  await wait(async()=>server.exitCode===null && (await fetch(api+"/health")).ok,"Spring Boot /health no disponible",55000);
  await wait(async()=>(await fetch(site)).ok,"Vite no disponible",15000);
  check(true,"Spring /health HTTP 200 y Vite en loopback ("+bport+", "+fport+")");
  profileDir=fs.mkdtempSync(path.join(os.tmpdir(),"shoparmas-e2e-browser-"));
  const browser=child(edge,["--headless=new","--disable-gpu","--disable-extensions","--no-first-run","--no-default-browser-check","--remote-debugging-port=0","--user-data-dir="+profileDir,"about:blank"],frontend);
  const debugPort=await wait(()=>fs.readFileSync(path.join(profileDir,"DevToolsActivePort"),"utf8").split(/\r?\n/)[0],"Edge DevTools no disponible",22000);
  const tabs=await (await fetch("http://127.0.0.1:"+debugPort+"/json/list")).json();
  ws=new WebSocket(tabs.find(t=>t.type==="page").webSocketDebuggerUrl);
  await new Promise((resolve,reject)=>{ ws.addEventListener("open",resolve,{once:true});ws.addEventListener("error",reject,{once:true}); });
  ws.addEventListener("message",({data})=>{
    const m=JSON.parse(data);
    if(m.id && pending.has(m.id)){const h=pending.get(m.id);pending.delete(m.id);clearTimeout(h.timer);m.error?h.reject(new Error(m.error.message)):h.resolve(m.result);return;}
    if(m.method==="Fetch.requestPaused") {
      send("Fetch.fulfillRequest",{requestId:m.params.requestId,responseCode:200,
        responseHeaders:[{name:"Content-Type",value:"image/webp"}],body:webp.toString("base64")})
        .catch(error=>{serverLog+=error.message;});
    }
  });
  await send("Page.enable");
  await send("Runtime.enable");
  await send("Fetch.enable",{patterns:[{urlPattern:urlImgBb}]});


  const sql = (query) => d(["exec",container,"psql","-XAt","-v","ON_ERROR_STOP=1","-U",user,"-d",db,"-c",query]);
  const apiPost = (route,body,token) => fetch(api+"/api/v1/"+route,{method:"POST",
    headers:{"Content-Type":"application/json",Accept:"application/hal+json",...(token && {Authorization:"Bearer "+token})},
    body:JSON.stringify(body)});
  const otro="otro-"+email;
  check((await apiPost("registro",{correo:otro,nombreUsuario:userName,contrasena:password})).ok,"Segunda cuenta ficticia registrada");
  await go(site,"/login");
  await click("REGISTRO");
  await fill('input[placeholder="Carl Johnson"]',userName);
  await fill("input[type=email]",email);
  await fill("input[type=password]",password);
  await fill('input[placeholder="Repite tu contraseña"]',password);
  await click("CREAR CUENTA");
  await has("Cuenta creada");
  check(true,"Registro desde la interfaz");
  const comuna=sql("with r as (insert into region(nombre_region) values ('E2E "+nonce+"') returning id_region) insert into comuna(nombre_comuna,id_region) select 'Comuna E2E',id_region from r returning id_comuna").split(/\s+/)[0];
  const direcciones=sql("insert into direccion(id_usuario,id_comuna,calle,numero) select id_usuario,"+comuna+",'Calle E2E','10' from usuario where correo in ('"+email+"','"+otro+"')").trim();
  check(direcciones==="INSERT 0 2","Direcciones de ambos compradores preparadas");
  const ids=(correo)=>sql("select id_direccion from direccion join usuario using(id_usuario) where correo='"+correo+"'");
  const propia=Number(ids(email)), ajena=Number(ids(otro));
  const metodo=Number(sql("select id_metodo_envio from metodoenvio where nombre_metodo='Despacho a domicilio'"));
  const slug="checkout-e2e-"+nonce;
  const producto=Number(sql("insert into producto(nombre_producto,slug,precio,stock,id_estado_arma,id_subcategoria) select 'Objeto E2E de juego','"+slug+"',25.50,2,(select min(id_estado_arma) from estadoarma),(select min(id_subcategoria) from subcategoria) returning id_producto").split(/\s+/)[0]);

  await go(site,"/login");
  await has("INICIAR SESIÓN");
  await fill("input[type=email]",email);
  await fill("input[type=password]",password);
  await click("ENTRAR");
  await readyPath("/home",userName);
  await has("Objeto E2E de juego");
  check(true,"Catálogo muestra el producto de la base temporal");
  const token=await evaluate("sessionStorage.getItem("+JSON.stringify(key)+")");
  check(typeof token === "string" && token.length > 0, "Login completado en Edge");
  secrets.push(token);
  await send('Page.reload',{ignoreCache:true});
  await readyPath('/home',userName);
  check(true,'Sesión restaurada al recargar');
  await go(site,"/product/"+slug);
  await has("Objeto E2E de juego");
  const favorito = async (activo) => {
    const selector='button[aria-label="'+(activo?'Quitar':'Agregar')+' Objeto E2E de juego '+(activo?'de':'a')+' favoritos"]';
    await wait(()=>evaluate(encoded(s=>{const b=document.querySelector(s);if(!b||b.disabled)return false;b.click();return true;},selector)),"Botón de favoritos no disponible");
    const esperado=activo?"0":"1";
    await wait(()=>sql("select count(*) from favorito where id_producto="+producto)===esperado,"Favorito no actualizado en SQL");
  };
  await favorito(false);
  await go(site,"/stash");
  await has("Objeto E2E de juego");
  await go(site,"/product/"+slug);
  await favorito(true);
  check(true,"Favorito agregado, visible al regresar y retirado");

  await go(site,"/direcciones");
  await click("Agregar dirección");
  await fill('#direccion-calle',"Dirección adicional E2E");
  await fill('#direccion-numero',"20");
  await fill(".address-form select",comuna);
  await click("Guardar dirección");
  await has("Dirección adicional E2E");
  const accionDireccion = (calle, accion) => wait(()=>evaluate(encoded((nombre, texto)=>{
    const card=[...document.querySelectorAll(".address-card")].find(el=>el.querySelector("h2")?.textContent===nombre);
    const button=[...(card?.querySelectorAll("button")??[])].find(el=>el.textContent.trim()===texto&&!el.disabled);
    if(!button) return false;
    button.click();
    return true;
  },calle,accion)),"Acción de dirección no disponible: "+accion);
  await accionDireccion("Dirección adicional E2E 20","Editar");
  await fill('#direccion-calle',"Dirección editada E2E");
  await click("Guardar dirección");
  await has("Dirección editada E2E");
  await accionDireccion("Dirección editada E2E 20","Eliminar");
  await click("Confirmar eliminación");
  await wait(()=>evaluate('!document.body.textContent.includes("Dirección editada E2E")'),
    "La dirección eliminada sigue visible");
  check(sql("select count(*) from direccion where calle='Dirección editada E2E'")==="0",
    "Mis direcciones permite crear, editar y eliminar una dirección propia");

  await go(site,"/product/"+slug);
  await has("Objeto E2E de juego");
  await click("Agregar al carrito");
  await wait(()=>evaluate("JSON.parse(localStorage.getItem('carrito'))?.length===1"),"Carrito no persistido");
  await go(site,"/cart");
  await click("+");
  await wait(()=>evaluate("JSON.parse(localStorage.getItem('carrito'))?.[0]?.quantity===2"),"Cantidad no guardada");
  await send("Page.reload",{ignoreCache:true});
  await has("Objeto E2E de juego");
  check(await evaluate("JSON.parse(localStorage.getItem('carrito'))?.[0]?.quantity===2"),"Cantidad modificada persiste al recargar");
  await go(site,"/checkout");
  await has("Despacho a domicilio");
  await fill("#datos-compra select",String(metodo));
  await has("Calle E2E 10, Comuna E2E");
  await fill("#datos-compra label:nth-of-type(2) select",String(propia));
  await click("Revisar pedido");
  await has("Precios y disponibilidad verificados");
  // Guarda el cuerpo en memoria del navegador para repetirlo sin leer el secreto de la sesión.
  await evaluate(`window.checkoutOriginal = null; const fetchReal=window.fetch; window.fetch=(url, opts)=>{if(url.endsWith("/api/v1/compra"))window.checkoutOriginal=opts.body;return fetchReal(url,opts)}`);
  await click("Confirmar compra");
  await has("Compra registrada");
  const confirmacion=await evaluate("JSON.parse(window.checkoutOriginal)");
  await wait(()=>evaluate("JSON.parse(localStorage.getItem('carrito'))?.length===0"),"Carrito no se vació");
  check(true,"Carrito vacío tras confirmación");
  const venta=Number(sql("select id_venta from venta where clave_compra='"+confirmacion.claveIdempotencia+"'"));
  check(venta>0 && sql("select count(*) from detalleventa where id_venta="+venta+" and id_producto="+producto)==="1","Venta y detalle persistidos en SQL");
  check(sql("select stock from producto where id_producto="+producto)==="0","Stock descontado");
  const repetida=await apiPost("compra",confirmacion,token);
  check(repetida.ok && (await repetida.json()).idVenta===venta,"Misma clave devuelve la venta original");
  const {claveIdempotencia,revisionPrecio,...pedido}=confirmacion;
  check((await apiPost("compra/cotizacion",{...pedido,idDireccion:ajena},token)).status===404,"Dirección ajena rechazada");
  const agotada=await apiPost("compra",{...confirmacion,claveIdempotencia:require("node:crypto").randomUUID()},token);
  check(agotada.status===409 && (await agotada.json()).codigo==="STOCK_INSUFICIENTE","Stock insuficiente informado sin venta parcial");
  check(sql("select count(*) from detalleventa where id_producto="+producto)==="1","Solo existe la venta original");
  const get = (route, bearer) => fetch(api+"/api/v1/"+route,
    {headers:bearer ? {Authorization:"Bearer "+bearer} : {}});
  check((await get("producto")).status===401 && (await get("producto",token)).status===403,
    "Listado administrativo protegido para visitante y Usuario");
  const otroLogin=await fetch(api+"/api/v1/login",{method:"POST",headers:{"Content-Type":"application/json"},
    body:JSON.stringify({correo:otro,contrasena:password})});
  const otroToken=(await otroLogin.json()).accessToken;
  secrets.push(otroToken);
  check((await get("venta/"+venta,otroToken)).status===404,"Otra cuenta no puede leer la venta");
  await go(site,"/home");
  await readyPath("/home",userName);
  await click("Cerrar sesión");
  await wait(()=>evaluate("sessionStorage.getItem("+JSON.stringify(key)+")===null"),"Logout no retiró el token");
  check(sql("update usuario set id_rol=(select id_rol from rol where nombre_rol='Administrador') where correo='"+otro+"'")==="UPDATE 1",
    "Rol Administrador asignado en la base temporal");
  await go(site,"/login?e2e=admin");
  await readyPath("/login","INICIAR SESIÓN");
  await fill("input[type=email]",otro);
  await fill("input[type=password]",password);
  await click("ENTRAR");
  try {
    await readyPath("/admin","Objeto E2E de juego");
  } catch (error) {
    const estado=await evaluate(`JSON.stringify({ruta:location.pathname, mensaje:document.querySelector('[role=alert], .auth-message, .input-error')?.textContent})`);
    throw new Error(error.message+" "+estado);
  }
  check(true,"Administrador autentica y consulta el listado desde Edge");
  const adminToken=await evaluate("sessionStorage.getItem("+JSON.stringify(key)+")");
  secrets.push(adminToken);
  const tarjeta = async (nombre, accion) => wait(()=>evaluate(encoded((n,a)=>{
    const card=[...document.querySelectorAll("article")].find(el=>el.querySelector("h3")?.textContent===n);
    const b=[...(card?.querySelectorAll("button")??[])].find(el=>el.textContent.trim()===a);
    if(!b||b.disabled)return false;
    b.click();return true;
  },nombre,accion)),"Acción administrativa no disponible: "+accion);
  const nombre="Producto ficticio administración";
  const editado="Producto ficticio editado";
  const adminSlug="integracion-admin-"+nonce;
  const sub=sql("select min(id_subcategoria) from subcategoria");
  const estado=sql("select min(id_estado_arma) from estadoarma");
  await click("Agregar producto");
  for (const [campo,valor] of Object.entries({nombreProducto:nombre,slug:adminSlug,precio:"15",stock:"4",idSubcategoria:sub,idEstadoArma:estado}))
    await fill("[name="+campo+"]",valor);
  await click("Crear producto");
  await has("Producto creado");
  const adminId=Number(sql("select id_producto from producto where slug='"+adminSlug+"'"));
  check(adminId>0,"Administrador crea un producto con referencias válidas");
  await fill("[name=nombreProducto]",editado);
  await click("Guardar cambios");
  await has("Producto actualizado.");
  await tarjeta(editado,"Editar");
  await has("Sin imágenes registradas.");
  if (!(await evaluate('!!document.querySelector("input[type=file]")'))) await click("Agregar imagen");
  await fill(".admin-form input[maxlength='500']","/-img/Pistola.jpg");
  await click("Guardar imagen");
  await has("Imagen guardada.");
  check(sql("select count(*) from imagenproducto where id_producto="+adminId)==="1","Metadato visible y persistido");
  await click("Editar imagen");
  await fill(".admin-form input[maxlength='500']","/-img/Pistola.jpg?e2e=1");
  await click("Guardar imagen");
  await has("/-img/Pistola.jpg?e2e=1");
  await evaluate("window.confirm=()=>true");
  await click("Eliminar imagen");
  await has("Imagen eliminada.");
  await click("Productos");
  const anterior=await (await get("producto/"+adminId,adminToken)).json();
  const publicar = (activo, revision) => fetch(api+"/api/v1/producto/publicacion/"+adminId,
    {method:"PUT", headers:{"Content-Type":"application/json", Authorization:"Bearer "+adminToken},
      body:JSON.stringify({activo, revision})});
  check((await publicar(false,anterior.revision)).status===204,"Publicación valida la revisión vigente");
  await tarjeta(editado,"Desactivar");
  await has("El producto fue modificado por otra operación");
  check((await publicar(true,anterior.revision)).status===409,"Revisión obsoleta rechazada por el servidor");
  await tarjeta(editado,"Activar");
  await has("Producto activado.");
  check((await get("catalogo/"+adminId)).ok && sql("select count(*) from imagenproducto where id_producto="+adminId)==="0",
    "Catálogo ve la publicación y la eliminación del metadato coincide con SQL");
  const subirComoUsuario=new FormData();
  subirComoUsuario.set("idProducto",String(adminId));
  subirComoUsuario.set("archivo",new Blob([webp],{type:"image/webp"}),"producto.webp");
  check((await fetch(api+"/api/v1/imagen-producto/archivo",{method:"POST",body:subirComoUsuario,
    headers:{Authorization:"Bearer "+token}})).status===403,"Usuario comprador no puede cargar imágenes");
  await tarjeta(editado,"Editar");
  if (!(await evaluate('!!document.querySelector("input[type=file]")'))) await click("Agregar imagen");
  const seleccionarWebp=()=>evaluate(encoded(base64=>{
    const archivo=new File([Uint8Array.from(atob(base64),c=>c.charCodeAt(0))],"producto.webp",{type:"image/webp"});
    const transferencia=new DataTransfer();
    transferencia.items.add(archivo);
    const input=document.querySelector('input[type=file]');
    input.files=transferencia.files;
    input.dispatchEvent(new Event("change",{bubbles:true}));
  },webp.toString("base64")));
  await seleccionarWebp();
  await wait(()=>evaluate('document.querySelector(\'img[src^="blob:"]\')?.naturalWidth>0'),"Vista previa WEBP no disponible");
  await click("Guardar imagen");
  await has("Imagen guardada.");
  check(pasos.join("|")==="POST /1/upload","ImgBB recibió los bytes WEBP originales por multipart");
  check(sql("select url_imagen from imagenproducto where id_producto="+adminId)===urlImgBb
    && fs.readdirSync(almacen).length===0,"PostgreSQL guarda la URL directa sin escribir archivos locales");
  const detalle=await (await get("catalogo/"+adminId)).json();
  check(detalle.imagenes?.includes(urlImgBb),"El DTO público incluye la URL directa");
  const visibleImagen=(url)=>evaluate(encoded(src=>[...document.images].some(imagen=>imagen.src===src&&imagen.naturalWidth>0),url));
  await has(urlImgBb);
  rechazarImgBb=true;
  await click("Editar imagen");
  await seleccionarWebp();
  await click("Guardar imagen");
  await has("ImgBB no devolvió una imagen válida");
  check(sql("select url_imagen from imagenproducto where id_producto="+adminId)===urlImgBb,"El rechazo en un reemplazo conserva la URL");
  await go(site,"/home");
  await wait(()=>visibleImagen(urlImgBb),"WEBP no aparece en catálogo");
  await go(site,"/product/"+adminSlug);
  await wait(()=>visibleImagen(urlImgBb),"WEBP no aparece en detalle");
  check(true,"Edge decodificó el WEBP en catálogo y detalle");
  await go(site,"/admin");
  await readyPath("/admin",editado);
  await tarjeta(editado,"Editar");
  await evaluate("window.confirm=()=>true");
  await click("Eliminar imagen");
  await has("Imagen eliminada.");
  check(sql("select count(*) from imagenproducto where id_producto="+adminId)==="0",
    "Eliminar la imagen de ImgBB retira la referencia");
  const nombreLegado="2575abb3-400f-428b-ab95-cfef2f339c0f.bmp";
  const rutaBmp="/api/v1/imagen-producto/archivo/"+nombreLegado;
  fs.writeFileSync(path.join(almacen,nombreLegado),bmp);
  sql("insert into imagenproducto(id_producto,url_imagen) values ("+adminId+",'"+rutaBmp+"')");
  const respuestaBmp=await fetch(api+rutaBmp);
  check(respuestaBmp.ok && Buffer.from(await respuestaBmp.arrayBuffer()).equals(bmp),"El GET público sirve el BMP local antiguo");
  await go(site,"/product/"+adminSlug);
  await wait(()=>visibleImagen(api+rutaBmp),"BMP local antiguo no aparece en detalle");
  browser.kill();
}
run().catch(error=>{
  process.exitCode=1;
  let diagnostic = error.message;
  if(/no disponible/.test(diagnostic)) diagnostic += "\n"+serverLog.split(/\r?\n/).slice(-24).join("\n");
  for(const secret of secrets) diagnostic=diagnostic.split(secret).join("[redacted]");
  console.error("FAIL "+diagnostic);
}).finally(async()=>{
  try{ws?.close();}catch{}
  proveedor?.close();
  for(const p of children.reverse()) if(p.exitCode===null) p.kill();
  if(almacen && path.dirname(path.resolve(almacen))===path.resolve(os.tmpdir())
      && path.basename(almacen).startsWith("shoparmas-e2e-images-")){
    fs.rmSync(almacen,{recursive:true,force:true,maxRetries:5,retryDelay:200});
  }
  if(profileDir && path.dirname(path.resolve(profileDir))===path.resolve(os.tmpdir()) && path.basename(profileDir).startsWith("shoparmas-e2e-browser-")){
    try{fs.rmSync(profileDir,{recursive:true,force:true,maxRetries:5,retryDelay:200});}catch{console.log("AVISO perfil temporal de Edge pendiente de limpieza");}
  }
});

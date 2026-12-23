/* Admin only. No polling, no third-party telemetry, no draft or publication writes. */
(()=>{
 'use strict';
 const panel=document.getElementById('publicationDiagnostics');
 if(!panel)return;
 const output=document.getElementById('publicationDiagnosticsOutput');
 const buttons=panel.querySelectorAll('button');
 const labels={
  TRANSFER:'Transferencia',BACKUP:'Respaldo',VALIDATE:'Validación',CHECK_BASE:'Versión remota',UPLOAD:'Preparación del commit',VERIFY_TREE:'Verificación de archivos',UPDATE_REF:'Actualización de rama',CONFIRM_REF:'Confirmación remota',CONFIRMED:'Commit confirmado',
  RUNNING:'En curso',FAILED_BEFORE_REF:'Falló antes de actualizar la rama',CONFIRMATION_PENDING:'Confirmación pendiente · verifica antes de reintentar',COMMIT_CONFIRMED:'Commit confirmado (GitHub)',INTERRUPTED_CHECK_REMOTE:'Operación interrumpida · verifica GitHub',TRANSFER_ENDED:'Transferencia finalizada sin commit',
  READ_INCOMPLETE:'Lectura incompleta',REVISION_UNKNOWN:'Revisión no identificada',DIFFERENT_REVISIONS:'Revisiones distintas (puede ser intencional)',SAME_REVISION_AND_BYTES:'Misma revisión y bytes de configuración',SAME_REVISION_DIFFERENT_BYTES:'Misma revisión, contenido distinto',
  READ_FAILED:'No se pudo descargar o validar',READ_TIMEOUT:'Tiempo de espera agotado',READ_TLS:'Conexión segura rechazada',READ_HTTP:'El servidor rechazó la lectura',READ_TOO_LARGE:'Archivo supera el límite del lector',READ_INVALID:'Formato o integridad inválidos',READ_NETWORK:'No se pudo completar la conexión',REVISION_MATCH:'Coincide con última publicación local confirmada',REVISION_DIFFERS:'Distinta de última publicación local confirmada',BASE_UNKNOWN:'No hay referencia local confirmada'
 };
 const describe=value=>labels[value]||'Sin registro';
 const route=value=>value==='both'?'Dashboard + App':value==='app'?'App':value==='dashboard'?'Dashboard':'No disponible';
 const readLine=(title,item)=>title+': '+describe(item?.state)+(item?.revision?' · '+item.revision:'')+(item?.expectedRevision?' (esperada: '+item.expectedRevision+')':'');
 async function show(remote=false){
  if(!window.HypeAndroid){output.textContent='Diagnóstico disponible en Admin Android.';return}
  for(const button of buttons)button.disabled=true;
  output.textContent=remote?'Consultando los dos archivos públicos de origen…':'Consultando último intento…';
  try{
   const data=JSON.parse(await HypeAndroid.request(remote?'publisherReadback':'publisherDiagnostics'));
   const a=data.lastAttempt||{},r=data.readback;
   const lines=a.stage?['Último intento: '+route(a.target), 'Etapa: '+describe(a.stage), 'Estado: '+describe(a.state), 'Duración registrada: '+Math.round((Number(a.elapsedMs)||0)/1000)+' s · paquete '+((Number(a.packageBytes)||0)/1048576).toFixed(2)+' MiB']:['Todavía no hay un intento registrado por este diagnóstico.'];
   if(a.startedAtMs)lines.push('Inicio: '+new Date(a.startedAtMs).toLocaleString());
   if(data.busy)lines.push('Publicación en curso.');
   if(r)lines.push('', 'Origen: GitHub Raw (lectura solicitada)',readLine('Dashboard',r.dashboard),readLine('App',r.app),describe(r.relationship),'Verificado: '+r.checkedAt+' · '+Math.round(r.durationMs/1000)+' s','Esta lectura no confirma GitHub Pages ni la caché del teléfono.');
   output.textContent=lines.join('\n');
  }catch(e){output.textContent='No se pudo consultar el diagnóstico. Si una publicación está en curso, espera a que termine.'}
  finally{for(const button of buttons)button.disabled=false}
 }
 document.getElementById('publicationDiagnosticsLocal').addEventListener('click',()=>show(false));
 document.getElementById('publicationDiagnosticsRemote').addEventListener('click',()=>show(true));
})();

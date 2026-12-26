package com.skyrecom.le;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.util.Xml;
import android.view.View;
import android.widget.*;
import com.bodyslide.android.NativeBridge;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class BodySlideActivity extends Activity {
  static class SetEntry { String name; File file; public String toString(){return name;} }
  static class Preset { String name,set; Map<String,float[]> values=new LinkedHashMap<>(); public String toString(){return name+(set==null?"":"  ["+set+"]");} }
  static class SliderDef { String name; float defBig,defSmall; boolean hidden,zap; }
  static class SetMeta { String source,outputPath,outputFile; }
  static class ResolvedInput { File base,input; SetMeta meta; boolean exact; }

  private EditText rootEdit;
  private Spinner outfitSpinner, presetSpinner;
  private LinearLayout sliderBox;
  private TextView logView, statusView, warnView;
  private CheckBox bigMode, genWeights;
  private Button buildBtn, batchBtn, scanBtn, langBtn, pickBtn, permBtn, frontBtn, sideBtn, resetBtn, savePresetBtn;
  private TextView subView, rootLabel, logLabel, previewTitle, previewHint;
  private boolean en=false;
  private String t(String pt,String enStr){ return en?enStr:pt; }
  private PreviewView previewView;
  private TextView previewStatus;
  private final ExecutorService previewExec=Executors.newSingleThreadExecutor();
  private final Handler previewHandler=new Handler(Looper.getMainLooper());
  private int previewGen=0;
  private Runnable previewPending;
  private final List<SetEntry> sets=new ArrayList<>();
  private final List<Preset> presets=new ArrayList<>();
  private final List<SliderDef> defs=new ArrayList<>();
  private final Map<String,float[]> values=new LinkedHashMap<>(); // [big,small]
  private final ExecutorService exec=Executors.newSingleThreadExecutor();
  private boolean busy=false;

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    en=getSharedPreferences("bodyslide",MODE_PRIVATE).getBoolean("en",false);
    LinearLayout panes=new LinearLayout(this); panes.setOrientation(LinearLayout.HORIZONTAL);
    panes.setBackgroundColor(Color.rgb(18,20,24));
    ScrollView scroll=new ScrollView(this);
    LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(24,20,24,24);
    scroll.addView(root);
    panes.addView(scroll,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.MATCH_PARENT,1.15f));
    LinearLayout previewPane=new LinearLayout(this); previewPane.setOrientation(LinearLayout.VERTICAL);
    previewPane.setPadding(12,20,24,24);
    previewTitle=label("Preview"); previewPane.addView(previewTitle);
    previewView=new PreviewView(this);
    previewPane.addView(previewView,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,0,1f));
    previewStatus=text(t("Escolha um outfit para ver o preview.","Choose an outfit to see the preview."),13);
    previewStatus.setTextColor(Color.rgb(180,220,255)); previewPane.addView(previewStatus);
    LinearLayout previewBtns=row();
    frontBtn=button("Frente"); sideBtn=button("Lado"); resetBtn=button("Reset");
    previewBtns.addView(frontBtn,weight()); previewBtns.addView(sideBtn,weight()); previewBtns.addView(resetBtn,weight());
    previewPane.addView(previewBtns);
    previewHint=text("",12);
    previewHint.setTextColor(Color.GRAY); previewPane.addView(previewHint);
    panes.addView(previewPane,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.MATCH_PARENT,1f));
    frontBtn.setOnClickListener(v->previewView.resetView());
    sideBtn.setOnClickListener(v->previewView.sideView());
    resetBtn.setOnClickListener(v->previewView.resetView());
    LinearLayout titleRow=row();
    TextView title=text("BodySlide LE",26); title.setTextColor(Color.WHITE);
    titleRow.addView(title,weight());
    langBtn=button("EN"); titleRow.addView(langBtn);
    root.addView(titleRow);
    langBtn.setOnClickListener(v->{ en=!en;
      getSharedPreferences("bodyslide",MODE_PRIVATE).edit().putBoolean("en",en).apply();
      applyLanguage(); });
    subView=text("",14);
    subView.setTextColor(Color.LTGRAY); root.addView(subView);
    rootLabel=label(""); root.addView(rootLabel);
    rootEdit=new EditText(this); rootEdit.setTextColor(Color.WHITE); rootEdit.setHintTextColor(Color.GRAY);
    rootEdit.setText(readGameRoot()); root.addView(rootEdit);
    LinearLayout row1=row(); scanBtn=button("Escanear"); permBtn=button("Permissão arquivos"); pickBtn=button("Escolher pasta");
    row1.addView(scanBtn,weight()); row1.addView(pickBtn,weight()); row1.addView(permBtn,weight()); root.addView(row1);
    warnView=text("",13); warnView.setTextColor(Color.rgb(255,190,90)); root.addView(warnView); updateWarn();
    statusView=text("",14); statusView.setTextColor(Color.rgb(180,220,255)); root.addView(statusView);
    root.addView(label("Outfit / SliderSet"));
    outfitSpinner=new Spinner(this); root.addView(outfitSpinner);
    root.addView(label("Preset"));
    presetSpinner=new Spinner(this); root.addView(presetSpinner);
    LinearLayout row2=row(); bigMode=new CheckBox(this); bigMode.setText("");
    bigMode.setTextColor(Color.WHITE); bigMode.setChecked(true);
    genWeights=new CheckBox(this); genWeights.setText(""); genWeights.setTextColor(Color.WHITE); genWeights.setChecked(true);
    row2.addView(bigMode,weight()); row2.addView(genWeights,weight()); root.addView(row2);
    sliderBox=new LinearLayout(this); sliderBox.setOrientation(LinearLayout.VERTICAL); root.addView(sliderBox);
    LinearLayout row3=row(); buildBtn=button("Build"); batchBtn=button("Batch Build");
    savePresetBtn=button("Salvar preset");
    row3.addView(buildBtn,weight()); row3.addView(batchBtn,weight()); row3.addView(savePresetBtn,weight()); root.addView(row3);
    savePresetBtn.setOnClickListener(v->savePreset());
    logLabel=label("Log"); root.addView(logLabel);
    logView=text("",13); logView.setTextColor(Color.rgb(210,255,210)); logView.setTextIsSelectable(true); root.addView(logView);
    setContentView(panes);

    scanBtn.setOnClickListener(v->scan());
    pickBtn.setOnClickListener(v->{ try{ startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),77); }catch(Exception e){ log(t("Seletor indisponível: ","Picker unavailable: ")+e.getMessage()); } });
    permBtn.setOnClickListener(v->requestStorage());
    outfitSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
      public void onItemSelected(AdapterView<?> p,View v,int pos,long id){ if(pos>=0&&pos<sets.size()) loadSet(sets.get(pos),true); }
      public void onNothingSelected(AdapterView<?> p){}
    });
    presetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
      public void onItemSelected(AdapterView<?> p,View v,int pos,long id){ if(pos>=0&&pos<presets.size()) applyPreset(presets.get(pos)); }
      public void onNothingSelected(AdapterView<?> p){}
    });
    bigMode.setOnCheckedChangeListener((v,c)->{ renderSliders(); schedulePreview(150); });
    buildBtn.setOnClickListener(v->confirmBuild(false));
    batchBtn.setOnClickListener(v->confirmBuild(true));
    applyLanguage();
    log("Core: "+NativeBridge.INSTANCE.coreInfo());
    if(!hasStorage()) log(t("Sem acesso total a arquivos. Toque em Permissão arquivos.","No all-files access. Tap File permission."));
    scan();
  }
  @Override protected void onActivityResult(int req,int res,Intent data){
    super.onActivityResult(req,res,data);
    if(req==77&&res==RESULT_OK&&data!=null&&data.getData()!=null){
      try{
        String id=DocumentsContract.getTreeDocumentId(data.getData());
        String path=null;
        if(id!=null&&id.startsWith("primary:")) path="/storage/emulated/0/"+id.substring(8);
        else if(id!=null&&id.contains(":")) path="/storage/"+id.replaceFirst(":","/");
        if(path!=null){ rootEdit.setText(path); updateWarn(); log(t("Pasta escolhida: ","Folder chosen: ")+path); scan(); }
        else log(t("Não consegui converter a pasta escolhida: ","Could not convert the chosen folder: ")+id);
      }catch(Exception e){ log(t("Erro no seletor: ","Picker error: ")+e.getMessage()); }
    }
  }
  private void updateWarn(){
    String r=rootEdit.getText().toString().toLowerCase(Locale.US);
    boolean copy=r.contains("teste")||r.contains("copia")||r.contains("cópia")||r.contains("copy")||r.contains("backup")||r.contains("skyrecom");
    warnView.setText(copy?"":t("⚠ Esta parece a pasta principal do jogo. Para o primeiro teste, use uma cópia (ex.: Skyrim-SkyRecom-Teste). O Build grava meshes em Data/ (com backup).","⚠ This looks like the main game folder. For the first test, use a copy (e.g. Skyrim-SkyRecom-Teste). Build writes meshes into Data/ (with backup)."));
  }
  private void applyLanguage(){
    langBtn.setText(en?"PT":"EN");
    frontBtn.setText(t("Frente","Front")); sideBtn.setText(t("Lado","Side")); resetBtn.setText("Reset");
    previewHint.setText(t("Arraste pra girar • pinça pra zoom • atualiza ao mexer nos sliders",
        "Drag to rotate • pinch to zoom • updates as you move the sliders"));
    subView.setText(t("APK separado • motor BodyTool • usa a cópia selecionada do jogo • backup antes de gravar",
        "Standalone APK • BodyTool engine • uses the selected game copy • backup before writing"));
    rootLabel.setText(t("Pasta do jogo (contém Data/)","Game folder (contains Data/)"));
    scanBtn.setText(t("Escanear","Scan"));
    pickBtn.setText(t("Escolher pasta","Choose folder"));
    permBtn.setText(t("Permissão arquivos","File permission"));
    bigMode.setText(t("Editar BIG (desmarcado = SMALL)","Edit BIG (unchecked = SMALL)"));
    genWeights.setText(t("Gerar _0 e _1","Build _0 and _1"));
    savePresetBtn.setText(t("Salvar preset","Save preset"));
    updateWarn();
  }
  @Override protected void onDestroy(){ exec.shutdownNow(); previewExec.shutdownNow(); super.onDestroy(); }
  @Override protected void onPause(){ super.onPause(); if(previewView!=null) previewView.onPause(); }
  @Override protected void onResume(){ super.onResume(); if(previewView!=null) previewView.onResume(); }

  private TextView text(String s,int sp){ TextView t=new TextView(this); t.setText(s); t.setTextSize(sp); t.setPadding(0,8,0,8); return t; }
  private TextView label(String s){ TextView t=text(s,15); t.setTextColor(Color.rgb(255,214,140)); return t; }
  private Button button(String s){ Button b=new Button(this); b.setText(s); return b; }
  private LinearLayout row(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
  private LinearLayout.LayoutParams weight(){ return new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f); }
  private volatile boolean quietLog=false;
  private void log(String s){ if(quietLog) return; runOnUiThread(()->{ logView.append(s+"\n"); }); }
  private void status(String s){ runOnUiThread(()->statusView.setText(s)); }
  private boolean hasStorage(){ return Build.VERSION.SDK_INT<30 || Environment.isExternalStorageManager(); }
  private void requestStorage(){
    if(Build.VERSION.SDK_INT>=30 && !Environment.isExternalStorageManager()){
      try{ startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName()))); }
      catch(Exception e){ startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
    } else Toast.makeText(this,t("Acesso já concedido","Access already granted"),Toast.LENGTH_SHORT).show();
  }
  private String readGameRoot(){
    try{
      File f=new File("/storage/emulated/0/Documents/SKYRECOM_LE/last_game_root.txt");
      if(f.isFile()){ String s=new String(readAll(f),StandardCharsets.UTF_8).trim(); if(!s.isEmpty()) return s; }
    }catch(Exception ignored){}
    String[] guesses={"/storage/emulated/0/The Elder Scrolls V Skyrim/Skyrim-SkyRecom-Teste","/storage/emulated/0/Skyrim-SkyRecom-Teste","/storage/emulated/0/The Elder Scrolls V Skyrim/Skyrim","/storage/emulated/0/Skyrim"};
    for(String g:guesses) if(new File(g,"Data").isDirectory()) return g;
    return guesses[0];
  }
  private File gameRoot(){ return new File(rootEdit.getText().toString().trim()); }
  private static File childCI(File dir,String name){
    File direct=new File(dir,name); if(direct.exists()) return direct;
    File[] fs=dir.listFiles(); if(fs!=null) for(File f:fs) if(f.getName().equalsIgnoreCase(name)) return f;
    return direct;
  }
  private File dataDir(){
    File r=gameRoot(); String n=r.getName();
    if(n.equalsIgnoreCase("Data")) return r;
    if(n.equalsIgnoreCase("BodySlide")){ File d=r.getParentFile(); if(d!=null) d=d.getParentFile(); if(d!=null) return d; }
    if(n.equalsIgnoreCase("CalienteTools")){ File d=r.getParentFile(); if(d!=null) return d; }
    File d=childCI(r,"Data"); return d.isDirectory()?d:r;
  }
  private File projectDir(){
    File r=gameRoot();
    if(r.getName().equalsIgnoreCase("BodySlide")) return r;
    if(r.getName().equalsIgnoreCase("CalienteTools")) return childCI(r,"BodySlide");
    return childCI(childCI(dataDir(),"CalienteTools"),"BodySlide");
  }

  private void scan(){
    if(busy) return; busy=true; status(t("Escaneando...","Scanning...")); updateWarn();
    final String rootPath=rootEdit.getText().toString().trim();
    exec.execute(()->{
      try{
        File proj=projectDir();
        List<SetEntry> foundSets=new ArrayList<>(); List<Preset> foundPresets=new ArrayList<>();
        foundPresets.add(cesarPreset());
        log("Scan: raiz="+rootPath);
        log("Scan: "+t("projeto=","project=")+proj.getAbsolutePath()+" "+t("existe=","exists=")+proj.isDirectory()+" "+t("acesso total=","all-files access=")+hasStorage());
        if(!proj.isDirectory()) throw new IOException(t("Não achei ","Not found: ")+proj.getAbsolutePath());
        File setsDir=childCI(proj,"SliderSets"), presetsDir=childCI(proj,"SliderPresets");
        log("Scan: SliderSets="+setsDir.getAbsolutePath()+" "+t("existe=","exists=")+setsDir.isDirectory());
        log("Scan: SliderPresets="+presetsDir.getAbsolutePath()+" "+t("existe=","exists=")+presetsDir.isDirectory());
        // LE antigo guarda SliderSets em .xml (ex.: CalienteBody.xml); SE/novo usa .osp. Aceitar os dois.
        List<File> setFiles=new ArrayList<>(), xml=new ArrayList<>();
        collect(setsDir,new String[]{".osp",".xml"},setFiles);
        collect(presetsDir,new String[]{".xml"},xml);
        int osp=0,xmlSets=0; StringBuilder sample=new StringBuilder();
        for(File f:setFiles){ if(f.getName().toLowerCase(Locale.US).endsWith(".osp")) osp++; else xmlSets++;
          if(sample.length()<300) sample.append(f.getName()).append("; "); }
        log("Scan: "+t("arquivos SliderSets=","SliderSets files=")+setFiles.size()+" (.osp="+osp+", .xml="+xmlSets+") presetsXml="+xml.size());
        if(sample.length()>0) log("Scan: "+t("exemplos: ","examples: ")+sample);
        if(setFiles.isEmpty()){
          File[] kids=proj.listFiles(); StringBuilder sb=new StringBuilder();
          if(kids!=null) for(File k:kids) sb.append(k.getName()).append(k.isDirectory()?"/":"").append("; ");
          log("Scan: "+t("conteúdo de BodySlide/: ","BodySlide/ contents: ")+sb);
          File[] sk=setsDir.listFiles(); StringBuilder sb2=new StringBuilder();
          if(sk!=null) for(File k:sk) sb2.append(k.getName()).append(k.isDirectory()?"/":"").append("; ");
          log("Scan: "+t("conteúdo de SliderSets/: ","SliderSets/ contents: ")+(sk==null?t("(sem acesso/inexistente)","(no access/missing)"):sb2.toString()));
        }
        for(File f:setFiles) parseSets(f,foundSets);
        for(File f:xml) parsePresets(f,foundPresets);
        // dedupe nome+arquivo
        Map<String,SetEntry> uniq=new LinkedHashMap<>();
        for(SetEntry e:foundSets) uniq.put(e.name.toLowerCase(Locale.US)+"|"+e.file.getAbsolutePath().toLowerCase(Locale.US),e);
        foundSets=new ArrayList<>(uniq.values());
        Collections.sort(foundSets,(a,b)->a.name.compareToIgnoreCase(b.name));
        final List<SetEntry> fs2=foundSets; final List<Preset> fp2=foundPresets;
        final int nFiles=setFiles.size();
        runOnUiThread(()->{
          sets.clear(); sets.addAll(fs2); presets.clear(); presets.addAll(fp2);
          outfitSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,sets));
          presetSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,presets));
          status(sets.size()+" outfits • "+presets.size()+" presets • "+nFiles+t(" arquivos de SliderSet • "," SliderSet files • ")+proj.getAbsolutePath());
          log("Scan OK: "+sets.size()+" outfits, "+presets.size()+" presets, "+nFiles+t(" arquivos."," files."));
          if(sets.isEmpty()) log(t("Nenhum outfit: confira se SliderSets tem .xml/.osp (veja o diagnóstico acima) e se a pasta é a cópia certa.","No outfits: check that SliderSets has .xml/.osp files (see diagnostics above) and that the folder is the right copy."));
          int idx=0; for(int i=0;i<sets.size();i++) if(sets.get(i).name.equalsIgnoreCase("CBBE Body")) idx=i;
          if(!sets.isEmpty()) outfitSpinner.setSelection(idx);
          busy=false;
        });
      }catch(Exception e){ runOnUiThread(()->{ busy=false; status(t("Erro no scan","Scan error")); log(t("ERRO scan: ","SCAN ERROR: ")+e.getMessage()); }); }
    });
  }
  private Preset cesarPreset(){
    Preset p=new Preset(); p.name="Cesar CBBE Curvy 175"; p.set="CBBE Body";
    Object[][] v={{"Breasts",175f,175f},{"BreastsSmall",175f,175f},{"BigButt",175f,175f},{"Butt",175f,175f},
      {"ButtSmall",140f,140f},{"BreastWidth",40f,40f},{"BreastPerkiness",60f,60f},{"Waist",-15f,-15f},
      {"Thighs",100f,60f},{"Legs",80f,55f},{"ChubbyLegs",40f,40f},{"CalfSize",20f,20f},
      {"Hips",40f,30f},{"Arms",40f,40f},{"ChubbyArms",10f,10f}};
    for(Object[] x:v) p.values.put((String)x[0],new float[]{(Float)x[1],(Float)x[2]});
    return p;
  }
  private void collect(File dir,String[] exts,List<File> out){
    File[] fs=dir.listFiles(); if(fs==null) return;
    for(File f:fs){
      if(f.isDirectory()) collect(f,exts,out);
      else { String n=f.getName().toLowerCase(Locale.US);
        for(String ext:exts) if(n.endsWith(ext)){ out.add(f); break; } }
    }
  }
  private void parseSets(File f,List<SetEntry> out){
    int before=out.size();
    try(InputStream in=new FileInputStream(f)){
      XmlPullParser p=Xml.newPullParser(); p.setInput(in,null); int e;
      while((e=p.next())!=XmlPullParser.END_DOCUMENT){
        if(e==XmlPullParser.START_TAG){
          String tag=p.getName()==null?"":p.getName().toLowerCase(Locale.US);
          if(tag.equals("sliderset")||tag.equals("slidersetaddon")){
            String n=p.getAttributeValue(null,"name");
            if(n==null) n=p.getAttributeValue(null,"Name");
            if(n!=null&&!n.trim().isEmpty()){ SetEntry s=new SetEntry(); s.name=n.trim(); s.file=f; out.add(s); }
          }
        }
      }
    }catch(Exception ex){ log(t("Aviso SliderSet ","SliderSet warning ")+f.getName()+": "+ex.getMessage()+t(" (tentando leitura tolerante)"," (trying tolerant read)")); }
    if(out.size()==before){
      // Fallback tolerante: encoding/atributos fora do padrão
      try{
        String txt=new String(readAll(f),StandardCharsets.ISO_8859_1);
        Matcher m=Pattern.compile("<SliderSet(?:AddOn)?\\b[^>]*?\\bname\\s*=\\s*\"([^\"]+)\"",Pattern.CASE_INSENSITIVE).matcher(txt);
        while(m.find()){ String n=m.group(1).trim(); if(!n.isEmpty()){ SetEntry s=new SetEntry(); s.name=n; s.file=f; out.add(s); } }
      }catch(Exception ex){ log(t("Aviso SliderSet (fallback) ","SliderSet warning (fallback) ")+f.getName()+": "+ex.getMessage()); }
    }
    if(out.size()==before) log(t("Aviso: nenhum SliderSet em ","Warning: no SliderSet in ")+f.getName());
  }
  private void parsePresets(File f,List<Preset> out){
    try(InputStream in=new FileInputStream(f)){
      XmlPullParser p=Xml.newPullParser(); p.setInput(in,null); int e; Preset cur=null;
      while((e=p.next())!=XmlPullParser.END_DOCUMENT){
        if(e==XmlPullParser.START_TAG){
          if("Preset".equals(p.getName())){ cur=new Preset(); cur.name=p.getAttributeValue(null,"name"); cur.set=p.getAttributeValue(null,"set"); }
          else if(cur!=null&&"SetSlider".equals(p.getName())){
            String n=p.getAttributeValue(null,"name"), size=p.getAttributeValue(null,"size"), val=p.getAttributeValue(null,"value");
            if(n!=null&&val!=null){ float fv=Float.parseFloat(val); float[] a=cur.values.get(n); if(a==null){a=new float[]{0,0};cur.values.put(n,a);}
              if("small".equalsIgnoreCase(size)) a[1]=fv; else if("both".equalsIgnoreCase(size)){a[0]=fv;a[1]=fv;} else a[0]=fv; }
          }
        }else if(e==XmlPullParser.END_TAG&&"Preset".equals(p.getName())&&cur!=null){
          if(cur.name!=null&&!cur.name.trim().isEmpty()) out.add(cur); cur=null;
        }
      }
    }catch(Exception ex){ log(t("Aviso preset ","Preset warning ")+f.getName()+": "+ex.getMessage()); }
  }
  private void loadSet(SetEntry s,boolean autoPreset){
    exec.execute(()->{
      try{
        String json=NativeBridge.INSTANCE.parseSliderSet(s.file.getAbsolutePath(),s.name);
        JSONObject o=new JSONObject(json); JSONArray arr=o.optJSONArray("sliders");
        List<SliderDef> nd=new ArrayList<>();
        if(arr!=null) for(int i=0;i<arr.length();i++){ JSONObject j=arr.getJSONObject(i); SliderDef d=new SliderDef();
          d.name=j.optString("name"); d.defBig=(float)j.optDouble("defaultBig",0); d.defSmall=(float)j.optDouble("defaultSmall",0);
          d.hidden=j.optBoolean("hidden",false); d.zap=j.optBoolean("zap",false); if(!d.name.isEmpty()) nd.add(d); }
        runOnUiThread(()->{
          defs.clear(); defs.addAll(nd); values.clear();
          for(SliderDef d:defs) values.put(d.name,new float[]{d.defBig,d.defSmall});
          status(s.name+": "+defs.size()+" sliders");
          if(autoPreset){
            int best=-1; for(int i=0;i<presets.size();i++){ Preset p=presets.get(i);
              if(p.set!=null&&p.set.equalsIgnoreCase(s.name)){ if(p.name.toLowerCase(Locale.US).contains("cesar")){best=i;break;} if(best<0)best=i; } }
            if(best>=0){ presetSpinner.setSelection(best); applyPreset(presets.get(best)); }
          }
          renderSliders(); schedulePreview(150);
        });
      }catch(Exception e){ log(t("ERRO sliders ","ERROR sliders ")+s.name+": "+e.getMessage()); }
    });
  }
  private void applyPreset(Preset p){
    for(SliderDef d:defs){ float[] v=p.values.get(d.name); values.put(d.name,v==null?new float[]{d.defBig,d.defSmall}:new float[]{v[0],v[1]}); }
    log(t("Preset aplicado: ","Preset applied: ")+p.name); renderSliders(); schedulePreview(150);
  }
  private void renderSliders(){
    sliderBox.removeAllViews(); final int idx=bigMode.isChecked()?0:1;
    for(SliderDef d:defs){
      if(d.hidden) continue;
      float[] v=values.get(d.name); if(v==null){v=new float[]{d.defBig,d.defSmall};values.put(d.name,v);}
      final float[] fv=v; final SliderDef fd=d;
      TextView lab=text(d.name+"  "+Math.round(v[idx]),14); lab.setTextColor(Color.WHITE); sliderBox.addView(lab);
      SeekBar sb=new SeekBar(this); sb.setMax(500); sb.setProgress(Math.max(0,Math.min(500,Math.round(v[idx]+200))));
      sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
        public void onProgressChanged(SeekBar s,int prog,boolean user){ fv[idx]=prog-200; lab.setText(fd.name+"  "+Math.round(fv[idx])); if(user) schedulePreview(600); }
        public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){ schedulePreview(120); }
      });
      sliderBox.addView(sb);
    }
    if(defs.isEmpty()) sliderBox.addView(label(t("Nenhum slider carregado. Escaneie e escolha um outfit.","No sliders loaded. Scan and choose an outfit.")));
  }
  private File shapeDataDir(){ return childCI(projectDir(),"ShapeData"); }
  private SetMeta readMeta(SetEntry s){
    SetMeta meta=new SetMeta();
    try(InputStream in=new FileInputStream(s.file)){
      XmlPullParser p=Xml.newPullParser(); p.setInput(in,null);
      boolean inSet=false; int depth=0,setDepth=-1,e;
      while((e=p.next())!=XmlPullParser.END_DOCUMENT){
        if(e==XmlPullParser.START_TAG){
          depth++;
          String tag=p.getName()==null?"":p.getName().toLowerCase(Locale.US);
          if(!inSet&&(tag.equals("sliderset")||tag.equals("slidersetaddon"))){
            String n=p.getAttributeValue(null,"name"); if(n==null)n=p.getAttributeValue(null,"Name");
            if(n!=null&&n.trim().equalsIgnoreCase(s.name)){ inSet=true; setDepth=depth; }
          }else if(inSet){
            String v=null;
            try{ v=p.nextText(); }catch(Exception ignored){}
            if(v!=null){
              v=v.trim();
              if(tag.equals("sourcefile")&&meta.source==null) meta.source=v;
              else if(tag.equals("outputpath")&&meta.outputPath==null) meta.outputPath=v;
              else if(tag.equals("outputfile")&&meta.outputFile==null) meta.outputFile=v;
            }
            depth--; // nextText consumiu o END_TAG correspondente
          }
        }else if(e==XmlPullParser.END_TAG){
          if(inSet&&depth==setDepth) break;
          depth--;
        }
      }
    }catch(Exception ex){ log(t("Aviso meta ","Meta warning ")+s.name+": "+ex.getMessage()); }
    if(meta.source==null||meta.outputPath==null){
      try{
        String txt=new String(readAll(s.file),StandardCharsets.ISO_8859_1);
        Matcher sm=Pattern.compile("<SliderSet(?:AddOn)?\\b[^>]*?\\bname\\s*=\\s*\""+Pattern.quote(s.name)+"\"[^>]*>(.*?)</SliderSet(?:AddOn)?\\s*>",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(txt);
        String block=sm.find()?sm.group(1):txt;
        if(meta.source==null){ Matcher m=Pattern.compile("<SourceFile\\b[^>]*>([^<]+)</SourceFile\\s*>",Pattern.CASE_INSENSITIVE).matcher(block); if(m.find())meta.source=m.group(1).trim(); }
        if(meta.outputPath==null){ Matcher m=Pattern.compile("<OutputPath\\b[^>]*>([^<]+)</OutputPath\\s*>",Pattern.CASE_INSENSITIVE).matcher(block); if(m.find())meta.outputPath=m.group(1).trim(); }
        if(meta.outputFile==null){ Matcher m=Pattern.compile("<OutputFile\\b[^>]*>([^<]+)</OutputFile\\s*>",Pattern.CASE_INSENSITIVE).matcher(block); if(m.find())meta.outputFile=m.group(1).trim(); }
      }catch(Exception ignored){}
    }
    return meta;
  }
  private static String normRel(String path){
    if(path==null)return "";
    String r=path.trim().replace('\\','/');
    r=r.replaceFirst("^[A-Za-z]:/","/");
    while(r.startsWith("./"))r=r.substring(2);
    return r;
  }
  private static File resolveCI(File base,String rel){
    File cur=base;
    for(String part:normRel(rel).split("/")){
      if(part.isEmpty()||part.equals("."))continue;
      if(part.equals("..")){ File parent=cur.getParentFile(); if(parent!=null)cur=parent; continue; }
      cur=childCI(cur,part);
    }
    return cur;
  }
  private ResolvedInput resolveInput(SetEntry s,File staging) throws IOException{ return resolveInput(s,staging,false); }
  private ResolvedInput resolveInput(SetEntry s,File staging,boolean quiet) throws IOException{
    ResolvedInput r=new ResolvedInput(); r.meta=readMeta(s);
    File shape=shapeDataDir();
    String source=normRel(r.meta.source);
    log("Build "+s.name+": SourceFile="+(source.isEmpty()?t("(não lido)","(not read)"):source)
      +" OutputPath="+(r.meta.outputPath==null?t("(não lido)","(not read)"):r.meta.outputPath)
      +" OutputFile="+(r.meta.outputFile==null?t("(não lido)","(not read)"):r.meta.outputFile));
    if(source.isEmpty()){
      r.base=shape; r.input=shape; r.exact=false;
      log("Build "+s.name+t(": base nativa (padrão BodyTool/ShapeData)=",": native base (BodyTool/ShapeData default)=")+shape.getAbsolutePath()+t(" existe="," exists=")+shape.isDirectory());
      return r;
    }
    if(source.startsWith("/")){
      File direct=new File(source);
      if(direct.isFile()){ r.base=new File("/"); r.input=direct; r.exact=true;
        log("Build "+s.name+t(": entrada resolvida=",": resolved input=")+direct.getAbsolutePath()+" base=/"); return r; }
    }
    List<File> bases=new ArrayList<>();
    bases.add(shape); bases.add(projectDir()); bases.add(dataDir()); bases.add(gameRoot());
    File parent=s.file.getParentFile(); if(parent!=null)bases.add(parent);
    File dataParent=dataDir().getParentFile(); if(dataParent!=null)bases.add(dataParent);
    Set<String> seen=new HashSet<>();
    for(File base:bases){
      if(base==null||!seen.add(base.getAbsolutePath().toLowerCase(Locale.US)))continue;
      File exact=new File(base,source);
      if(exact.isFile()){ r.base=base; r.input=exact; r.exact=true;
        log("Build "+s.name+t(": entrada resolvida=",": resolved input=")+exact.getAbsolutePath()+" base nativa="+base.getAbsolutePath()); return r; }
    }
    for(File base:bases){
      if(base==null)continue;
      File ci=resolveCI(base,source);
      if(ci.isFile()){
        // O núcleo junta base+SourceFile com a caixa exata do XML. Se só há match
        // case-insensitive, espelha entrada + dados vizinhos num staging com a caixa do XML.
        File mirror=new File(staging,"native-input-"+s.name.replaceAll("[^A-Za-z0-9._-]","_"));
        File mirrored=new File(mirror,source);
        copy(ci,mirrored);
        File srcDir=ci.getParentFile(), dstDir=mirrored.getParentFile();
        File[] siblings=srcDir==null?null:srcDir.listFiles();
        if(siblings!=null&&dstDir!=null)for(File f:siblings){
          String n=f.getName().toLowerCase(Locale.US);
          if(f.isFile()&&(n.endsWith(".bsd")||n.endsWith(".osd")||n.endsWith(".tri")||n.endsWith(".xml")))
            copy(f,new File(dstDir,f.getName()));
        }
        r.base=mirror; r.input=mirrored; r.exact=false;
        log("Build "+s.name+t(": entrada resolvida (case-insensitive)=",": resolved input (case-insensitive)=")+ci.getAbsolutePath()
          +t(" espelho="," mirror=")+mirrored.getAbsolutePath()+t(" base nativa="," native base=")+mirror.getAbsolutePath());
        return r;
      }
    }
    r.base=shape; r.input=new File(shape,source); r.exact=false;
    StringBuilder tried=new StringBuilder();
    for(File base:bases)if(base!=null)tried.append(new File(base,source).getAbsolutePath()).append("; ");
    log("Build "+s.name+t(": entrada NÃO encontrada. Esperada=",": input NOT found. Expected=")+r.input.getAbsolutePath()+t(" tentativas="," tried=")+tried);
    return r;
  }
  private void schedulePreview(long delayMs){
    if(previewPending!=null) previewHandler.removeCallbacks(previewPending);
    previewPending=this::runPreview;
    previewHandler.postDelayed(previewPending,delayMs);
  }
  private void runPreview(){
    int pos=outfitSpinner.getSelectedItemPosition();
    if(pos<0||pos>=sets.size()||defs.isEmpty()) return;
    final SetEntry s=sets.get(pos);
    final boolean useBig=bigMode.isChecked();
    final Map<String,float[]> snap=new LinkedHashMap<>();
    for(SliderDef d:defs){ float[] v=values.get(d.name);
      snap.put(d.name,v==null?new float[]{d.defBig,d.defSmall}:v.clone()); }
    final int gen=++previewGen;
    previewStatus.setText(t("Preview: gerando ","Preview: building ")+s.name+"...");
    previewExec.execute(()->{
      try{
        File staging=new File(getCacheDir(),"preview-staging");
        ResolvedInput resolved;
        quietLog=true;
        try{ resolved=resolveInput(s,staging,true); } finally{ quietLog=false; }
        String[] names=snap.keySet().toArray(new String[0]);
        float[] big=new float[names.length],small=new float[names.length];
        for(int i=0;i<names.length;i++){ big[i]=snap.get(names[i])[0]; small[i]=snap.get(names[i])[1]; }
        byte[] blob=NativeBridge.INSTANCE.previewMesh(resolved.base.getAbsolutePath(),
            s.file.getAbsolutePath(),s.name,useBig,names,big,small);
        PreviewView.Parsed parsed=PreviewView.parse(blob);
        runOnUiThread(()->{
          if(gen!=previewGen) return;
          if(parsed.error!=null){ previewStatus.setText(t("Preview indisponível: ","Preview unavailable: ")+parsed.error); return; }
          previewView.setMesh(parsed);
          previewStatus.setText("Preview "+s.name+" ("+(useBig?"BIG":"SMALL")+"): "
              +parsed.shapes.size()+" shapes • "+parsed.tris+t(" triângulos • sem textura"," triangles • no texture"));
        });
      }catch(Exception e){
        runOnUiThread(()->{ if(gen==previewGen) previewStatus.setText(t("Preview indisponível: ","Preview unavailable: ")+e.getMessage()); });
      }
    });
  }
  private void savePreset(){
    int pos=outfitSpinner.getSelectedItemPosition();
    if(pos<0||pos>=sets.size()||defs.isEmpty()){ Toast.makeText(this,t("Escaneie e escolha um outfit","Scan and choose an outfit"),Toast.LENGTH_SHORT).show(); return; }
    final SetEntry s=sets.get(pos);
    final EditText input=new EditText(this); input.setHint(t("Nome do preset (ex.: Meu Corpo 1)","Preset name (e.g. My Body 1)"));
    new AlertDialog.Builder(this).setTitle(t("Salvar preset","Save preset")).setView(input)
      .setNegativeButton(t("Cancelar","Cancel"),null)
      .setPositiveButton(t("Salvar","Save"),(d,w)->{
        String name=input.getText().toString().trim();
        if(name.isEmpty()){ Toast.makeText(this,t("Dê um nome ao preset","Give the preset a name"),Toast.LENGTH_SHORT).show(); return; }
        exec.execute(()->{
          try{
            File dir=childCI(projectDir(),"SliderPresets"); dir.mkdirs();
            String fileName="Cesar-"+name.replaceAll("[^A-Za-z0-9._-]","_")+".xml";
            File out=new File(dir,fileName);
            StringBuilder sb=new StringBuilder();
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<SliderPresets>\n");
            sb.append("    <Preset name=\"").append(escXml(name)).append("\" set=\"").append(escXml(s.name)).append("\">\n");
            for(SliderDef def:defs){ float[] v=values.get(def.name);
              float bv=v==null?def.defBig:v[0], sv=v==null?def.defSmall:v[1];
              sb.append("        <SetSlider name=\"").append(escXml(def.name))
                .append("\" size=\"big\" value=\"").append(trimNum(bv)).append("\" />\n");
              sb.append("        <SetSlider name=\"").append(escXml(def.name))
                .append("\" size=\"small\" value=\"").append(trimNum(sv)).append("\" />\n");
            }
            sb.append("    </Preset>\n</SliderPresets>\n");
            try(OutputStream os=new FileOutputStream(out)){ os.write(sb.toString().getBytes(StandardCharsets.UTF_8)); }
            Preset p=new Preset(); p.name=name; p.set=s.name;
            for(SliderDef def:defs){ float[] v=values.get(def.name);
              p.values.put(def.name,v==null?new float[]{def.defBig,def.defSmall}:v.clone()); }
            runOnUiThread(()->{
              presets.add(p);
              presetSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,presets));
              presetSpinner.setSelection(presets.size()-1);
              log(t("Preset salvo: ","Preset saved: ")+out.getAbsolutePath());
              Toast.makeText(this,t("Preset salvo: ","Preset saved: ")+name,Toast.LENGTH_SHORT).show();
            });
          }catch(Exception e){ log(t("ERRO salvar preset: ","ERROR saving preset: ")+e.getMessage()); }
        });
      }).show();
  }
  private static String escXml(String s){ return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
  private static String trimNum(float v){ return v==Math.round(v)?String.valueOf(Math.round(v)):String.valueOf(v); }
  private void confirmBuild(boolean batch){
    if(busy){ Toast.makeText(this,t("Aguarde","Please wait"),Toast.LENGTH_SHORT).show(); return; }
    if(sets.isEmpty()){ Toast.makeText(this,t("Escaneie primeiro","Scan first"),Toast.LENGTH_SHORT).show(); return; }
    String msg=batch?(t("Batch Build em ","Batch Build on ")+sets.size()+t(" outfits?\nBackup dos meshes atuais será criado antes de gravar em Data/."," outfits?\nCurrent meshes will be backed up before writing into Data/."))
      :(t("Build do outfit selecionado?\nBackup dos meshes atuais será criado antes de gravar em Data/.","Build the selected outfit?\nCurrent meshes will be backed up before writing into Data/."));
    new AlertDialog.Builder(this).setTitle("BodySlide LE").setMessage(msg)
      .setNegativeButton(t("Cancelar","Cancel"),null).setPositiveButton("Build",(d,w)->doBuild(batch)).show();
  }
  private void doBuild(boolean batch){
    busy=true; buildBtn.setEnabled(false); batchBtn.setEnabled(false); status(t("Buildando...","Building..."));
    final List<SetEntry> todo=new ArrayList<>();
    if(batch) todo.addAll(sets); else todo.add(sets.get(outfitSpinner.getSelectedItemPosition()));
    final Map<String,float[]> snap=new LinkedHashMap<>(); for(Map.Entry<String,float[]> e:values.entrySet()) snap.put(e.getKey(),e.getValue().clone());
    final boolean gen=genWeights.isChecked();
    exec.execute(()->{
      int ok=0,fail=0,files=0; String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
      File data=dataDir(); File staging=new File(projectDir(),".skyrecom-staging/"+stamp);
      File backup=new File(projectDir(),"Backups/"+stamp);
      try{
        for(SetEntry s:todo){
          try{
            // defaults for this set + current values by name
            Map<String,float[]> vals=new LinkedHashMap<>();
            String json=NativeBridge.INSTANCE.parseSliderSet(s.file.getAbsolutePath(),s.name);
            JSONArray arr=new JSONObject(json).optJSONArray("sliders");
            if(arr!=null) for(int i=0;i<arr.length();i++){ JSONObject j=arr.getJSONObject(i);
              vals.put(j.optString("name"),new float[]{(float)j.optDouble("defaultBig",0),(float)j.optDouble("defaultSmall",0)}); }
            for(Map.Entry<String,float[]> e:snap.entrySet()) if(vals.containsKey(e.getKey())) vals.put(e.getKey(),e.getValue().clone());
            String[] names=vals.keySet().toArray(new String[0]); float[] big=new float[names.length],small=new float[names.length];
            for(int i=0;i<names.length;i++){ big[i]=vals.get(names[i])[0]; small[i]=vals.get(names[i])[1]; }
            File out=new File(staging,s.name.replaceAll("[^A-Za-z0-9._-]","_")); out.mkdirs();
            ResolvedInput resolved=resolveInput(s,staging);
            String outRel=normRel(resolved.meta.outputPath);
            String outFile=normRel(resolved.meta.outputFile);
            if(!outRel.isEmpty()||!outFile.isEmpty())
              log("Build "+s.name+t(": saída esperada=",": expected output=")+new File(data,outRel+(outFile.isEmpty()?"":"/"+outFile)).getAbsolutePath()
                +" staging="+out.getAbsolutePath());
            // BodyTool passa ShapeData/ como dataRoot; Data/ fazia o núcleo procurar
            // Data/CalienteBody/CalienteBody.nif em vez de .../BodySlide/ShapeData/CalienteBody/...
            String res=NativeBridge.INSTANCE.buildOutfit(resolved.base.getAbsolutePath(),s.file.getAbsolutePath(),s.name,out.getAbsolutePath(),gen,names,big,small);
            JSONObject ro=new JSONObject(res);
            if(!ro.optBoolean("ok",false)) throw new IOException(ro.optString("error",t("build falhou","build failed")));
            JSONArray fs=ro.optJSONArray("files"); int deployed=0;
            if(fs!=null) for(int i=0;i<fs.length();i++){ JSONObject fo=fs.getJSONObject(i);
              String gp=fo.optString("gamePath").replace('\\','/'); while(gp.startsWith("/")) gp=gp.substring(1);
              File src=new File(fo.optString("stagingPath")); if(!src.isFile()||gp.isEmpty()) continue;
              File dst=new File(data,gp);
              if(dst.isFile()) copy(dst,new File(backup,gp));
              copy(src,dst); deployed++;
              log("Build "+s.name+t(": saída ",": output ")+src.getAbsolutePath()+" -> "+dst.getAbsolutePath());
            }
            if(deployed==0) throw new IOException(t("nenhum mesh gerado/implantado","no mesh generated/deployed"));
            ok++; files+=deployed; log("OK "+s.name+": "+deployed+" mesh(es)");
          }catch(Exception e){ fail++; log(t("FALHOU ","FAILED ")+s.name+": "+e.getMessage()); }
        }
      }finally{
        final int fok=ok,ffail=fail,ffiles=files;
        runOnUiThread(()->{ busy=false; buildBtn.setEnabled(true); batchBtn.setEnabled(true);
          status("Build: "+fok+" ok, "+ffail+t(" falhas, "," failed, ")+ffiles+" meshes");
          log(t("Fim. Backup: ","Done. Backup: ")+backup.getAbsolutePath()+"\nStaging: "+staging.getAbsolutePath()); });
      }
    });
  }
  private static byte[] readAll(File f) throws IOException{
    try(InputStream in=new FileInputStream(f); ByteArrayOutputStream out=new ByteArrayOutputStream()){
      byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0) out.write(buf,0,n); return out.toByteArray();
    }
  }
  private static void copy(File src,File dst) throws IOException{
    File parent=dst.getParentFile(); if(parent!=null) parent.mkdirs();
    try(InputStream in=new FileInputStream(src); OutputStream out=new FileOutputStream(dst)){
      byte[] buf=new byte[65536]; int n; while((n=in.read(buf))>0) out.write(buf,0,n);
    }
  }
}

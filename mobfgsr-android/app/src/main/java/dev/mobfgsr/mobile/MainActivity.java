package dev.mobfgsr.mobile;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.PowerManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.opengl.GLSurfaceView;
import android.opengl.GLES30;
import android.opengl.Matrix;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.nio.*;
import java.util.Locale;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class MainActivity extends Activity {
    private GLSurfaceView surface;
    private TextView status,testBanner;
    private ProgressBar testProgress;
    private Button suiteButton,reportButton;
    private final java.util.ArrayList<Button> manualButtons=new java.util.ArrayList<>();
    private final java.util.ArrayList<View> manualRows=new java.util.ArrayList<>();
    private boolean suiteUi=false,resumed=false;
    private int savedDisplayMode=0;private float savedRefresh=0;
    private Lab lab;
    private float lastTouch;
    volatile long vsyncTime=0;volatile boolean vsyncDriven=false;
    void setVsyncDriven(boolean enabled){if(vsyncDriven==enabled)return;vsyncDriven=enabled;runOnUiThread(()->{if(surface!=null&&vsyncDriven==enabled){surface.setRenderMode(enabled?GLSurfaceView.RENDERMODE_WHEN_DIRTY:GLSurfaceView.RENDERMODE_CONTINUOUSLY);surface.requestRender();}});}
    final Choreographer.FrameCallback vsyncCallback=new Choreographer.FrameCallback(){public void doFrame(long t){vsyncTime=t;if(vsyncDriven&&surface!=null)surface.requestRender();Choreographer.getInstance().postFrameCallback(this);}};
    volatile int thermal=-1,batteryTemp=-1;
    volatile float refresh=60;
    private void thermalSample(){
        if(Build.VERSION.SDK_INT>=29){PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);thermal=pm.getCurrentThermalStatus();}
        Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b!=null)batteryTemp=b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
        refresh=getWindowManager().getDefaultDisplay().getRefreshRate();
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0b1420);
        surface=new GLSurfaceView(this);
        surface.setEGLContextClientVersion(3);
        surface.setEGLConfigChooser(8,8,8,8,24,0);
        surface.setPreserveEGLContextOnPause(true);

        LinearLayout top=new LinearLayout(this); top.setOrientation(LinearLayout.VERTICAL);
        top.setBackgroundColor(0xDD091522);
        LinearLayout buttons=new LinearLayout(this);
        status=new TextView(this); status.setTextColor(Color.WHITE); status.setTextSize(10); status.setLines(6); status.setTextIsSelectable(true); status.setPadding(12,3,8,3);
        testBanner=new TextView(this);testBanner.setTextColor(Color.WHITE);testBanner.setTextSize(14);testBanner.setPadding(12,6,8,3);testBanner.setMinLines(2);testBanner.setText("Готов к автотесту");
        top.addView(testBanner,new LinearLayout.LayoutParams(-1,-2));
        testProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);testProgress.setMax(1000);top.addView(testProgress,new LinearLayout.LayoutParams(-1,14));
        LinearLayout suiteRow=new LinearLayout(this);top.addView(suiteRow);
        suiteButton=button(suiteRow,"АВТОТЕСТ / СТАРТ");manualButtons.remove(suiteButton);
        suiteButton.setOnClickListener(v->{if(suiteUi){lab.suiteCancel=true;suiteButton.setEnabled(false);testBanner.setText("Остановка…");}else if(lab.pipeTesting||lab.benchmarkRunning){testBanner.setText("Сначала остановите текущий тест");}else{setSuiteUi(true);requestHighRefresh();lab.suiteRequested=true;testBanner.setText("Подготовка автоматического теста…");}});
        top.addView(status,new LinearLayout.LayoutParams(-1,-2)); top.addView(buttons);manualRows.add(buttons);
        root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        thermalSample();
        lab=new Lab(this);
        surface.setRenderer(lab);
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        Button mode=button(buttons,"4 views"); mode.setOnClickListener(v->{lab.mode=(lab.mode+1)%Lab.NAMES.length;mode.setText(Lab.NAMES[lab.mode]);});
        Button auto=button(buttons,"AUTO off"); auto.setOnClickListener(v->{lab.automatic=!lab.automatic;auto.setText(lab.automatic?"AUTO on":"AUTO off");});
        Button stress=button(buttons,"Stress off"); stress.setOnClickListener(v->{lab.stress=!lab.stress;stress.setText(lab.stress?"Stress on":"Stress off");});
        Button bench=button(buttons,"Bench / stop"); bench.setOnClickListener(v->{if(lab.benchmarkRunning)lab.cancelBench=true;else lab.benchRequested=true;});
        Button strict=button(buttons,"Calibrate");strict.setOnClickListener(v->{if(lab.benchmarkRunning)lab.cancelBench=true;else lab.strictRequested=true;});
        LinearLayout opts=new LinearLayout(this);top.addView(opts);manualRows.add(opts);
        Button resolution=button(opts,"960×432");resolution.setOnClickListener(v->{lab.resolutionChoice=(lab.resolutionChoice+1)%Lab.WIDTHS.length;int width=Lab.WIDTHS[lab.resolutionChoice];resolution.setText(width+"×"+(width*9/20));});
        Button objects=button(opts,"144 objs");objects.setOnClickListener(v->{lab.objectChoice=(lab.objectChoice+1)%Lab.OBJECTS.length;objects.setText(Lab.OBJECTS[lab.objectChoice]+" objs");});
        Button detail=button(opts,"Mesh 1");detail.setOnClickListener(v->{lab.detailChoice=(lab.detailChoice+1)%3;detail.setText("Mesh "+Lab.DETAIL[lab.detailChoice]);});
        Button lights=button(opts,"24 lights");lights.setOnClickListener(v->{lab.lightChoice=(lab.lightChoice+1)%Lab.LIGHTS.length;lights.setText(Lab.LIGHTS[lab.lightChoice]+" lights");});
        Button base=button(opts,"30 base");base.setOnClickListener(v->{lab.baseChoice=(lab.baseChoice+1)%Lab.BASE.length;base.setText(Lab.BASE[lab.baseChoice]+" base");});
        Button mult=button(opts,"FG ×2");mult.setOnClickListener(v->{lab.multChoice=(lab.multChoice+1)%3;mult.setText("FG ×"+(lab.multChoice+2));});
        LinearLayout perf=new LinearLayout(this);top.addView(perf);manualRows.add(perf);
        Button shader=button(perf,"Shader Auto");shader.setOnClickListener(v->{lab.wantShader=(lab.wantShader+1)%7;shader.setText(Lab.SHADER_BUTTON[lab.wantShader]);});
        Button geom=button(perf,"Geo Auto");geom.setOnClickListener(v->{lab.wantGeom=(lab.wantGeom+1)%5;geom.setText(new String[]{"Geo Auto","Geo raw","Geo index","Geo back","Geo compact"}[lab.wantGeom]);});
        Button gather=button(perf,"GPU timer");gather.setOnClickListener(v->{lab.wantLiveTimer=!lab.wantLiveTimer;gather.setText(lab.wantLiveTimer?"GPU timer":"Timer off");});
        Button pacing=button(perf,"Pace v15");pacing.setOnClickListener(v->{lab.wantPace=(lab.wantPace+1)%3;pacing.setText(new String[]{"Pace v15","Pace even","Pace v14"}[lab.wantPace]);});
        Button dyn=button(perf,"Dyn SR on");dyn.setOnClickListener(v->{lab.wantDynamicSR=!lab.wantDynamicSR;dyn.setText(lab.wantDynamicSR?"Dyn SR on":"Dyn SR off");});
        reportButton=button(perf,"Отчёт");manualButtons.remove(reportButton);reportButton.setOnClickListener(v->{String result=lab.finalReport;if(lab.pipeTesting||lab.benchmarkRunning||suiteUi){testBanner.setText("Тест выполняется — дождитесь завершения");return;}showReport(result.isEmpty()?lab.lastReport:result);});
        LinearLayout pipeRow=new LinearLayout(this);top.addView(pipeRow);manualRows.add(pipeRow);
        Button pipeButton=button(pipeRow,"Pipe Auto");pipeButton.setOnClickListener(v->{lab.wantPipe=(lab.wantPipe+1)%6;pipeButton.setText(new String[]{"Pipe Auto","Pipe direct","Dual 1","Dual 2","Old Q1","Old Q2"}[lab.wantPipe]);});
        Button pipeTest=button(pipeRow,"Pipe A/B");pipeTest.setOnClickListener(v->{if(lab.pipeTesting)lab.pipeCancel=true;else lab.pipeTestRequested=true;});
        Button soak=button(pipeRow,"Stability 60s");soak.setOnClickListener(v->{if(lab.pipeTesting)lab.pipeCancel=true;else lab.soakRequested=true;});
        Button sync=button(pipeRow,"Sync grid");sync.setOnClickListener(v->{lab.wantGrid=!lab.wantGrid;sync.setText(lab.wantGrid?"Sync grid":"Sync v22");});
        Button load=button(pipeRow,"Load 45s");load.setOnClickListener(v->{if(lab.pipeTesting)lab.pipeCancel=true;else lab.loadRequested=true;});
        LinearLayout rateRow=new LinearLayout(this);top.addView(rateRow);manualRows.add(rateRow);
        Button rate=button(rateRow,"Rate 60/90/120");rate.setOnClickListener(v->{if(lab.pipeTesting)lab.pipeCancel=true;else lab.rateRequested=true;});
        Button autoFG=button(rateRow,"FG fixed");autoFG.setOnClickListener(v->{lab.wantAdaptiveFG=!lab.wantAdaptiveFG;autoFG.setText(lab.wantAdaptiveFG?"FG adaptive":"FG fixed");});
        LinearLayout prodRow=new LinearLayout(this);top.addView(prodRow);manualRows.add(prodRow);
        Button endurance=button(prodRow,"Endurance 180s");endurance.setOnClickListener(v->{if(lab.pipeTesting)lab.pipeCancel=true;else lab.enduranceRequested=true;});
        Button metadata=button(prodRow,"Meta private");metadata.setOnClickListener(v->{lab.wantSharedMeta=!lab.wantSharedMeta;metadata.setText(lab.wantSharedMeta?"Meta shared":"Meta private");});
        root.addView(surface,new LinearLayout.LayoutParams(-1,0,1));
        surface.setOnTouchListener((v,e)->{if(suiteUi)return true;if(e.getActionMasked()==MotionEvent.ACTION_DOWN){lastTouch=e.getX();return true;} if(e.getActionMasked()==MotionEvent.ACTION_MOVE){lab.yaw+= (e.getX()-lastTouch)*0.004f;lastTouch=e.getX();return true;}return true;});
        setContentView(root);
        String previous=getPreferences(MODE_PRIVATE).getString("suite_report","");if(!previous.isEmpty()){lab.finalReport=previous;testBanner.setText("Сохранён предыдущий отчёт — нажмите «Отчёт»");}
    }
    void requestHighRefresh(){
        WindowManager.LayoutParams a=getWindow().getAttributes();savedDisplayMode=a.preferredDisplayModeId;savedRefresh=a.preferredRefreshRate;
        Display display=getWindowManager().getDefaultDisplay();Display.Mode current=display.getMode(),best=current;
        for(Display.Mode m:display.getSupportedModes())if(m.getPhysicalWidth()==current.getPhysicalWidth()&&m.getPhysicalHeight()==current.getPhysicalHeight()&&m.getRefreshRate()>best.getRefreshRate())best=m;
        a.preferredDisplayModeId=best.getModeId();a.preferredRefreshRate=best.getRefreshRate();getWindow().setAttributes(a);
    }
    void setSuiteUi(boolean busy){suiteUi=busy;for(View v:manualRows)v.setVisibility(busy?View.GONE:View.VISIBLE);status.setLines(busy?2:6);for(Button b:manualButtons)b.setEnabled(!busy);if(reportButton!=null)reportButton.setEnabled(!busy);suiteButton.setText(busy?"СТОП / АВТОТЕСТ":"АВТОТЕСТ / СТАРТ");suiteButton.setEnabled(true);if(busy)testProgress.setProgress(0);}
    void showReport(String data){new android.app.AlertDialog.Builder(this).setTitle("MobFGSR v28 — отчёт").setMessage(data).setPositiveButton("Закрыть",null).setNeutralButton("Копировать",(d,w)->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("MobFGSR",data));}).show();}
    void banner(String message,int progress){runOnUiThread(()->{testBanner.setText(message);testProgress.setProgress(Math.max(0,Math.min(1000,progress)));});}
    void suiteFinished(String data,boolean success){runOnUiThread(()->{getPreferences(MODE_PRIVATE).edit().putString("suite_report",data).apply();WindowManager.LayoutParams a=getWindow().getAttributes();a.preferredDisplayModeId=savedDisplayMode;a.preferredRefreshRate=savedRefresh;getWindow().setAttributes(a);setSuiteUi(false);testBanner.setText(success?"ГОТОВО — полный отчёт. Нажмите «Отчёт» для копирования.":"ОСТАНОВЛЕНО — частичный отчёт сохранён.");if(success)testProgress.setProgress(1000);if(resumed&&!isFinishing())showReport(data);});}

    private Button button(LinearLayout row,String s){Button b=new Button(this);b.setText(s);b.setTextSize(11);b.setMinHeight(0);b.setMinimumHeight(0);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));manualButtons.add(b);return b;}
    void report(String s){if(lab!=null)lab.lastReport=s;runOnUiThread(()->{thermalSample();status.setText(suiteUi?s.split("\\n",2)[0]:s);});}
    @Override protected void onResume(){super.onResume();resumed=true;Choreographer.getInstance().postFrameCallback(vsyncCallback);if(surface!=null)surface.onResume();}
    @Override protected void onPause(){resumed=false;Choreographer.getInstance().removeFrameCallback(vsyncCallback);vsyncTime=0;if(surface!=null){surface.queueEvent(()->{if(lab!=null)lab.pauseDual();});surface.onPause();}super.onPause();}

    static final class Lab implements GLSurfaceView.Renderer {
        static final String[] NAMES={"4 views","Native","Low","FG","SR+FG","SR only","Error map"};
        static final int[] WIDTHS={960,1280,1920,2400},OBJECTS={144,1024,4096,10000},DETAIL={1,2,3},LIGHTS={24,4,16,48,64},BASE={30,15,20,40,60};
        volatile int resolutionChoice,objectChoice,detailChoice,lightChoice,baseChoice,multChoice;
        volatile boolean benchmarkRunning,cancelBench,strictRequested;
        boolean strictRunning=false,strictStress=false,strictCpuSaved,strictGatherSaved;
        int strictIndex,strictThermalMin,strictThermalMax,strictBatteryMin,strictBatteryMax;
        final double[][][] strictWall=new double[4][9][3],strictGpu=new double[4][9][3];
        final double[][] strictVisibility=new double[4][9];long submittedSum,possibleSum,visibilityDraws;
        final double[] candidateMse=new double[4],candidateSsim=new double[4],realMse=new double[4],realSsim=new double[4],tierMse=new double[4],tierSsim=new double[4];
        double sampleRealMse,sampleRealSsim;
        int strictQualityIndex=0,strictWinner=0,savedVariant=0,savedWantShader=0,calibratedVariant=0;
        boolean strictQuality=false,liveTrusted=false;int rejectedTimers=0;double cadence=0;
        String calibrationKey="",driverVersion="";volatile int wantShader=0;int appliedShader=-1,activeVariant=0;
        static final String[] SHADER_BUTTON={"Shader Auto","Legacy v14","Universal","Spec GLSL","Spec CPU","Depth CPU","Fused CPU"};
        static final String[] VARIANT={"Legacy v14","Universal CPU/old","Spec GLSL","Spec CPU","Depth CPU","Fused CPU"};
        int legacyProgram,universalProgram,depthFG,depthSR,fusedSR;
        int indexedVao,indexVbo,indexOriginal,indexOutward,compactVbo,indexCount;boolean centersReady=false;
        final float[] centers=new float[Geometry.MAX*3],visibleIds=new float[Geometry.MAX],frustumPlanes=new float[24];
        final FloatBuffer visibleBuffer=ByteBuffer.allocateDirect(Geometry.MAX*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        volatile int wantGeom=0;int activeGeom=0,calibratedGeom=0,savedGeom=0,appliedGeom=-1,lastVisible=144;boolean compactAvailable=false;
        volatile boolean wantLiveTimer=true;boolean appliedLiveTimer=true;
        static final String[] GEO={"Raw","Indexed","Backface","Compact"};final int[] specGLSL=new int[3],specCPU=new int[3];
        final java.util.HashMap<Integer,java.util.HashMap<String,Integer>> uniformMaps=new java.util.HashMap<>();
        String strictHeader="";
        int resApplied=-1,objApplied=-1,detailApplied=-1,lightApplied=-1,baseApplied=-1,multApplied=-1;
        int objectCount=144,meshDetail=1,vertexCount=36,lightCount=24,baseFps=30,multiplier=2;
        long nextDue=0,lastEmit=0;boolean lastReal=true;int callbacks=0;
        final double[] transitionIntervals=new double[120];int transN=0,transPos=0;
        int errorBlit;boolean timerSupported=false;
        final int TIME_ELAPSED=0x88bf,GPU_DISJOINT=0x8fbb;
        final float[] clearColor={.045f,.075f,.12f,1},clearId={0,0,0,0},clearDepth={1};
        final float[] viewMatrix=new float[16],projectionMatrix=new float[16],combinedMatrix=new float[16];
        final java.util.HashMap<String,Integer> uniformCache=new java.util.HashMap<>();
        int queryId;
        volatile boolean wantCpuLights=true,wantFastGather=false,wantNewPace=true,wantDynamicSR=true;
        boolean cpuLights=true,fastGather=false,newPace=true,dynamicSR=true;
        volatile int wantPace=0;int appliedPace=0,shortFrames=0;
        volatile String lastReport="No results yet",finalReport="";
        volatile boolean suiteRequested=false,suiteCancel=false;
        boolean wantTransformCache=false,wantValidation=false;TransformCache transformCache;
        AutoSuite suite;ImageValidation baselineValidation,sharedValidation;boolean sharedExact=false,cacheExact=false;boolean suiteCooling=false,suitePreparing=false,suiteLaunch=false;long suiteSince=0,suiteUiAt=0;int suiteBattery=-1;int[] suiteSavedInts;boolean[] suiteSavedBools;final StringBuilder suiteLog=new StringBuilder();
        final FrameControl.Clock clock=new FrameControl.Clock();
        final FrameControl.Policy policy=new FrameControl.Policy();
        int savedTier,activeEpoch=0,realSamples=0,fgSamples=0;
        double realGpu=0,fgGpu=0;
        final int QN=8;final int[] liveQuery=new int[QN],livePhase=new int[QN],liveEpoch=new int[QN],queryValue=new int[1],disjointValue=new int[1];
        final boolean[] pending=new boolean[QN];int liveActive=-1;
        final float[] lightPos=new float[64*4],lightColor=new float[64*4];
        boolean lightColorsReady=false;float lightTime=Float.NaN;
        Target[] lowReduced=new Target[2];Target lastLow;
        int qualityTotal=4;
        final double[] phaseMse=new double[3];final int[] phaseCount=new int[3];
        int benchMode=1,benchFrames=0;double benchWall=0,benchGpu=0;boolean benchGpuValid=true;
        final double[] wallTimes=new double[8],gpuTimes=new double[8];
        final int BENCH_N=300,PHASE_N=60,BATCH=10;
        int qualityIndex;double[] qualityMse=new double[3],qualitySsim=new double[3];
        final MainActivity owner;
        volatile int mode=0; volatile boolean automatic=false,stress=false,benchRequested=false; volatile float yaw=0;
        int w,h,tw,th,lw,lh,vao,scene,blit,idx=0,phase=0,lastMode=-1,tier=0;
        boolean history=false,failed=false,instancing=true;
        int meshVbo,instanceVbo,quadVbo,quadVao,dummyTex; int coverage=0; String renderer="";
        int uniformFallback,uniformId;
        volatile int wantPipe=0;volatile boolean pipeTesting=false,pipeCancel=false,pipeTestRequested=false;
        DualPipeline dual;boolean dualUnavailable=false;
        volatile boolean soakRequested=false,loadRequested=false,rateRequested=false,enduranceRequested=false,wantGrid=true,wantAdaptiveFG=false,wantSharedMeta=false;
        boolean soakTesting=false,loadTesting=false,rateTesting=false,rateQuality=false,enduranceTesting=false;
        int endThermalMin=99,endThermalMax=-1,endBatteryMin=9999,endBatteryMax=-1,endChunk=0,endShown=0,endMissed=0,endRepeat=0;long endChunkStart=0;final StringBuilder enduranceLog=new StringBuilder();long[] liveDiagnostics=null;
        int rateQualityIndex=0;final double[] rateMse=new double[3],rateSsim=new double[3];int[] stageCounts=null;long[] stageDiagnostics=null;
        final PresentProbe presentProbe=new PresentProbe();long contentSerial=0;int loadStage=0;
        final String[] loadResults=new String[3];
        final VsyncStats vsyncLive=new VsyncStats(5000000000L),vsyncTrial=new VsyncStats();String dualSignature="";int dualPending=0;long dualLastPresent=0;
        int activePipe=0,testStage=0;long testStageStart=0,testMeasureStart=0,simNext=0;boolean measuring=false,queueStarted=false,pipeUnavailable=false;
        String pipelineReport="",testSignature="",pipeError="";
        float testYaw,testRefresh,testRefreshMin,testRefreshMax;final String[] testResults=new String[5];
        final FramePipeline.Slots queue=new FramePipeline.Slots();final FramePipeline.PresentClock presentClock=new FramePipeline.PresentClock();
        final FramePipeline.Stats pipeLive=new FramePipeline.Stats(5000000000L),pipeTrial=new FramePipeline.Stats();
        Snapshot[] snapshots=new Snapshot[3];int snapshotW=0,snapshotH=0;
        Target nativeT,fgL,fgH,fg75,fg875; Target[] low=new Target[2],high=new Target[2];
        float realTime,realYaw,oldJx,oldJy;
        long start,lastTick,reportStart,lastSwitch; int frames,reals,over,under,changes,late,jitterSequence;
        final double[] intervals=new double[120]; int intervalN=0,intervalPos=0;
        String benchmark="";
        Lab(MainActivity a){owner=a;}
        static final class Snapshot {
            int f,c;long sync,stamp;boolean real;
            Snapshot(int w,int h){
                int[] q=new int[1];GLES30.glGenFramebuffers(1,q,0);f=q[0];GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,f);
                GLES30.glGenTextures(1,q,0);c=q[0];GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,c);
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA8,w,h,0,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,null);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_LINEAR);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_LINEAR);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,c,0);
                GLES30.glDrawBuffers(1,new int[]{GLES30.GL_COLOR_ATTACHMENT0},0);
                if(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)!=GLES30.GL_FRAMEBUFFER_COMPLETE){free();throw new IllegalStateException("snapshot framebuffer");}
            }
            void clearFence(){if(sync!=0){GLES30.glDeleteSync(sync);sync=0;}}
            void free(){clearFence();if(c!=0)GLES30.glDeleteTextures(1,new int[]{c},0);if(f!=0)GLES30.glDeleteFramebuffers(1,new int[]{f},0);}
        }
        static class Target {
            int f,c,id,d,w,h;final boolean ownsMetadata;
            Target(int width,int height){this(width,height,true);}
            Target(int width,int height,boolean metadata){
                ownsMetadata=metadata;
                w=width;h=height;int[] q=new int[1];
                GLES30.glGenFramebuffers(1,q,0);f=q[0];GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,f);
                c=tex(GLES30.GL_RGBA8,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,true);
                if(metadata){id=tex(GLES30.GL_RG8,GLES30.GL_RG,GLES30.GL_UNSIGNED_BYTE,false);
                d=tex(GLES30.GL_DEPTH_COMPONENT24,GLES30.GL_DEPTH_COMPONENT,GLES30.GL_UNSIGNED_INT,false);}
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,c,0);
                if(metadata){attachMetadata(id,d);}
            }
            void attachMetadata(int ids,int depth){
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,f);id=ids;d=depth;
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT1,GLES30.GL_TEXTURE_2D,id,0);
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_DEPTH_ATTACHMENT,GLES30.GL_TEXTURE_2D,d,0);
                GLES30.glDrawBuffers(2,new int[]{GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_COLOR_ATTACHMENT1},0);
                if(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)!=GLES30.GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Incomplete framebuffer");
            }
            int tex(int internal,int format,int type,boolean linear){int[] q=new int[1];GLES30.glGenTextures(1,q,0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,q[0]);
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,internal,w,h,0,format,type,null);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,linear?GLES30.GL_LINEAR:GLES30.GL_NEAREST);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,linear?GLES30.GL_LINEAR:GLES30.GL_NEAREST);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_S,GLES30.GL_CLAMP_TO_EDGE);
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_WRAP_T,GLES30.GL_CLAMP_TO_EDGE);return q[0];}
            void free(){GLES30.glDeleteTextures(ownsMetadata?3:1,ownsMetadata?new int[]{c,id,d}:new int[]{c},0);GLES30.glDeleteFramebuffers(1,new int[]{f},0);}
        }
        static int shader(int kind,String s){int x=GLES30.glCreateShader(kind);GLES30.glShaderSource(x,s);GLES30.glCompileShader(x);int[] ok=new int[1];GLES30.glGetShaderiv(x,GLES30.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES30.glGetShaderInfoLog(x));return x;}
        static int program(String a,String b){int v=shader(GLES30.GL_VERTEX_SHADER,a),f=shader(GLES30.GL_FRAGMENT_SHADER,b),p=GLES30.glCreateProgram();GLES30.glAttachShader(p,v);GLES30.glAttachShader(p,f);GLES30.glLinkProgram(p);int[] ok=new int[1];GLES30.glGetProgramiv(p,GLES30.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(p));GLES30.glDeleteShader(v);GLES30.glDeleteShader(f);return p;}
        public void onSurfaceCreated(GL10 g,EGLConfig config){
            try{if(dual!=null){dual.abandon();dual=null;}if(suite!=null){pipeTesting=false;finishSuite("Stopped: GL context recreated");}presentProbe.surfaceChanged();contentSerial=0;dualUnavailable=false;failed=false; uniformCache.clear();uniformMaps.clear();legacyProgram=program(ShaderBank.LEGACY_VS,ShaderBank.LEGACY_FS);universalProgram=program(VS,FS);
                for(int k=0;k<3;k++){specGLSL[k]=program(ShaderBank.VS[k],ShaderBank.GLSL[k]);specCPU[k]=program(ShaderBank.VS[k],ShaderBank.CPU[k]);}
                depthFG=program(ShaderBank.VS[1],ShaderBank.DEPTH1);depthSR=program(ShaderBank.VS[2],ShaderBank.DEPTH2);fusedSR=program(ShaderBank.VS[2],ShaderBank.FUSED2);
                activeVariant=3;activeGeom=0;scene=specCPU[0];appliedShader=-1;appliedGeom=-1;centersReady=false;compactAvailable=false;liveTrusted=false;blit=program(QUAD,BLIT);errorBlit=program(QUAD,ERROR_BLIT);int[] q=new int[1];GLES30.glGenVertexArrays(1,q,0);vao=q[0];GLES30.glBindVertexArray(vao);
                setupMesh();setupIndexed();prepareCenters(); instancing=true; coverage=0; renderer=GLES30.glGetString(GLES30.GL_RENDERER);driverVersion=GLES30.glGetString(GLES30.GL_VERSION);
                checkGL("vertex setup");resApplied=-1;detailApplied=-1;objApplied=-1;lightApplied=-1;nextDue=0;lastEmit=0;benchmarkRunning=false;strictRunning=false;strictRequested=false;probeTimer();
                // All textures and buffers from a lost context are invalid.
                snapshots=new Snapshot[3];snapshotW=snapshotH=0;queue.reset();presentClock.reset();pipeLive.reset();pipeTrial.reset();activePipe=0;pipeUnavailable=false;pipeTesting=false;pipeTestRequested=false;queueStarted=false;simNext=0;
                nativeT=fgL=fgH=fg75=fg875=null;low=new Target[2];lowReduced=new Target[2];high=new Target[2];lastLow=null;history=false;lastMode=-1;lightColorsReady=false;lightTime=Float.NaN;clock.reset();
                start=System.nanoTime();lastTick=0;reportStart=start;owner.report("OpenGL ES: "+GLES30.glGetString(GLES30.GL_RENDERER));
            }catch(Exception ex){failed=true;owner.report("GPU initialization error: "+ex.getMessage());}
        }
        public void onSurfaceChanged(GL10 g,int width,int height){
            if(failed)return;try{presentProbe.surfaceChanged();contentSerial=0;w=width;h=height;if(width<2||height<2)return; if(nativeT==null)allocateTargets();
            }catch(Exception ex){failed=true;owner.report("GPU framebuffer error: "+ex.getMessage());}
        }
        void allocateTargets(){
                freeSnapshots();
                if(nativeT!=null){nativeT.free();fgL.free();fgH.free();fg75.free();fg875.free();for(Target t:low)t.free();for(Target t:lowReduced)if(t!=null)t.free();for(Target t:high)t.free();}
                // Fixed render sizes for fair four-way and isolated comparisons.
                tw=WIDTHS[resApplied<0?0:resApplied];th=tw*9/20;lw=tw/2;lh=th/2;
                nativeT=new Target(tw,th);fgH=new Target(tw,th);fg75=new Target(Math.max(1,tw*3/4),Math.max(1,th*3/4));fg875=new Target(tw*7/8,th*7/8);fgL=new Target(lw,lh);
                for(int i=0;i<2;i++){low[i]=new Target(lw,lh);lowReduced[i]=new Target(Math.max(1,lw*3/4),Math.max(1,lh*3/4));high[i]=new Target(tw,th);}lastLow=low[0];
                history=false;phase=0;idx=0;lastMode=-1;
                // Warm all shader paths and render targets before timed rendering.
                testGeometry();
                render(low[0],0,0,0,0,0,null,null,0,0,0,0);
                render(high[0],2,0,0,0,0,null,low[0],0,0,0,0);
                render(fgL,1,.016f,0,0,0,low[0],null,0,0,0,0);
                render(fgH,1,.016f,0,0,0,high[0],null,0,0,0,0);
                render(fg75,1,.016f,0,0,0,high[0],null,0,0,0,0);
                render(fg875,1,.016f,0,0,0,high[0],null,0,0,0,0);
                render(lowReduced[0],0,0,0,0,0,null,null,0,0,0,0);
                render(high[1],2,0,0,0,0,high[0],lowReduced[0],0,0,0,0);
                if(visible(lowReduced[0])<2||visible(high[1])<2)throw new IllegalStateException("Dynamic SR self-test: blank target");
                checkGL("warmup");
                if(visible(low[0])<2||visible(high[0])<2||visible(fgL)<2||visible(fgH)<2||visible(fg75)<2||visible(fg875)<2)throw new IllegalStateException("SR/FG self-test: blank target");
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);
                GLES30.glFinish();lastTick=0;lastEmit=0;nextDue=0;clock.reset();resetLive();intervalN=intervalPos=0;transN=transPos=0;
        }
        static FloatBuffer floats(float[] data){
            FloatBuffer b=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(data).position(0);return b;
        }
        int upload(float[] data){int[] q=new int[1];GLES30.glGenBuffers(1,q,0);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,q[0]);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,data.length*4,floats(data),GLES30.GL_STATIC_DRAW);return q[0];}
        void setupMesh(){
            float[][] vertices={{-1,-1,-1},{1,-1,-1},{1,1,-1},{-1,1,-1},{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}};
            int[] indices={0,3,2,0,2,1,4,5,6,4,6,7,0,4,7,0,7,3,1,2,6,1,6,5,0,1,5,0,5,4,3,7,6,3,6,2};
            float[][] normals={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,-1,0},{0,1,0}};
            GLES30.glBindVertexArray(vao);
            meshVbo=upload(makeMesh(1));GLES30.glEnableVertexAttribArray(0);GLES30.glVertexAttribPointer(0,3,GLES30.GL_FLOAT,false,24,0);
            GLES30.glEnableVertexAttribArray(1);GLES30.glVertexAttribPointer(1,3,GLES30.GL_FLOAT,false,24,12);
            float[] ids=new float[10000];for(int k=0;k<ids.length;k++)ids[k]=k;
            instanceVbo=upload(ids);GLES30.glEnableVertexAttribArray(2);GLES30.glVertexAttribPointer(2,1,GLES30.GL_FLOAT,false,4,0);GLES30.glVertexAttribDivisor(2,1);
            uniformFallback=u(scene,"useUniformId");uniformId=u(scene,"drawId");
            int[] q=new int[1];GLES30.glGenVertexArrays(1,q,0);quadVao=q[0];GLES30.glBindVertexArray(quadVao);
            quadVbo=upload(new float[]{-1,-1,3,-1,-1,3});GLES30.glEnableVertexAttribArray(0);GLES30.glVertexAttribPointer(0,2,GLES30.GL_FLOAT,false,8,0);
            GLES30.glBindVertexArray(0);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,0);
            GLES30.glGenTextures(1,q,0);dummyTex=q[0];GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,dummyTex);
            ByteBuffer pixel=ByteBuffer.allocateDirect(4);pixel.put(new byte[]{0,0,0,(byte)255}).position(0);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA8,1,1,0,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,pixel);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_NEAREST);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_NEAREST);
        }
        int uploadIndices(short[] data){
            int[] q=new int[1];GLES30.glGenBuffers(1,q,0);GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,q[0]);
            ShortBuffer buf=ByteBuffer.allocateDirect(data.length*2).order(ByteOrder.nativeOrder()).asShortBuffer();buf.put(data).position(0);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER,data.length*2,buf,GLES30.GL_STATIC_DRAW);return q[0];
        }
        void setupIndexed(){
            int[] q=new int[1];GLES30.glGenVertexArrays(1,q,0);indexedVao=q[0];GLES30.glBindVertexArray(indexedVao);
            Geometry.Mesh mesh=new Geometry.Mesh(1);indexVbo=upload(mesh.vertices);
            GLES30.glEnableVertexAttribArray(0);GLES30.glVertexAttribPointer(0,3,GLES30.GL_FLOAT,false,24,0);
            GLES30.glEnableVertexAttribArray(1);GLES30.glVertexAttribPointer(1,3,GLES30.GL_FLOAT,false,24,12);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,instanceVbo);GLES30.glEnableVertexAttribArray(2);GLES30.glVertexAttribPointer(2,1,GLES30.GL_FLOAT,false,4,0);GLES30.glVertexAttribDivisor(2,1);
            indexOriginal=uploadIndices(mesh.original);indexOutward=uploadIndices(mesh.outward);indexCount=mesh.original.length;
            GLES30.glGenBuffers(1,q,0);compactVbo=q[0];GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,compactVbo);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,Geometry.MAX*4,null,GLES30.GL_STREAM_DRAW);
            GLES30.glBindVertexArray(0);
        }
        void replaceIndices(int buffer,short[] data){
            ShortBuffer b=ByteBuffer.allocateDirect(data.length*2).order(ByteOrder.nativeOrder()).asShortBuffer();b.put(data).position(0);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,buffer);GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER,data.length*2,b,GLES30.GL_STATIC_DRAW);
        }
        void prepareCenters(){
            // GPU transform feedback: same procedural transform source as Spec CPU.
            int p=0,v=0,f=0,buf=0,tempVao=0;int[] q=new int[1];
            try{
                String source=ShaderBank.VS[0];int at=source.indexOf("void main()");
                String vertex=source.substring(0,at)+"out vec3 centerOut;void main(){vec3 n;transform(gl_VertexID,0.,vec3(0),vec3(0,1,0),centerOut,n);gl_Position=vec4(0,0,0,1);}";
                v=shader(GLES30.GL_VERTEX_SHADER,vertex);f=shader(GLES30.GL_FRAGMENT_SHADER,"#version 300 es\nprecision highp float;out vec4 c;void main(){c=vec4(0);}");
                p=GLES30.glCreateProgram();GLES30.glAttachShader(p,v);GLES30.glAttachShader(p,f);GLES30.glTransformFeedbackVaryings(p,new String[]{"centerOut"},GLES30.GL_INTERLEAVED_ATTRIBS);GLES30.glLinkProgram(p);
                GLES30.glGetProgramiv(p,GLES30.GL_LINK_STATUS,q,0);if(q[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(p));
                GLES30.glGenVertexArrays(1,q,0);tempVao=q[0];GLES30.glBindVertexArray(tempVao);
                GLES30.glGenBuffers(1,q,0);buf=q[0];GLES30.glBindBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,buf);GLES30.glBufferData(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,centers.length*4,null,GLES30.GL_STATIC_READ);
                GLES30.glBindBufferBase(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,buf);GLES30.glUseProgram(p);
                GLES30.glEnable(GLES30.GL_RASTERIZER_DISCARD);GLES30.glBeginTransformFeedback(GLES30.GL_POINTS);GLES30.glDrawArrays(GLES30.GL_POINTS,0,Geometry.MAX);GLES30.glEndTransformFeedback();GLES30.glDisable(GLES30.GL_RASTERIZER_DISCARD);
                GLES30.glFinish();GLES30.glBindBufferBase(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,0);GLES30.glBindBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,buf);
                java.nio.Buffer mapped=GLES30.glMapBufferRange(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,centers.length*4,GLES30.GL_MAP_READ_BIT);
                if(!(mapped instanceof ByteBuffer))throw new IllegalStateException("center map");
                ((ByteBuffer)mapped).order(ByteOrder.nativeOrder()).asFloatBuffer().get(centers);
                boolean ok=GLES30.glUnmapBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER);
                checkGL("GPU centers");if(!ok)throw new IllegalStateException("center unmap");
                for(int j=144;j<Geometry.MAX;j++){int i=j*3;if(!Float.isFinite(centers[i])||Math.abs(centers[i])>14||!Float.isFinite(centers[i+1])||centers[i+1]<0||centers[i+1]>4||!Float.isFinite(centers[i+2])||Math.abs(centers[i+2])>14)throw new IllegalStateException("invalid GPU center");}
                centersReady=compactAvailable=true;
            }catch(Exception e){centersReady=compactAvailable=false;android.util.Log.w("MobFGSR","GPU center fallback",e);}
            finally{
                GLES30.glDisable(GLES30.GL_RASTERIZER_DISCARD);GLES30.glBindBufferBase(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,0);GLES30.glBindBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0);GLES30.glBindVertexArray(0);GLES30.glUseProgram(0);
                if(buf!=0)GLES30.glDeleteBuffers(1,new int[]{buf},0);if(tempVao!=0)GLES30.glDeleteVertexArrays(1,new int[]{tempVao},0);if(p!=0)GLES30.glDeleteProgram(p);if(v!=0)GLES30.glDeleteShader(v);if(f!=0)GLES30.glDeleteShader(f);
                for(int i=0;i<16&&GLES30.glGetError()!=GLES30.GL_NO_ERROR;i++){}
            }
        }
        float[] makeMesh(int d){
            float[] out=new float[36*d*d*6];int k=0;
            int[][] faces={{2,0,-1},{2,0,1},{0,2,-1},{0,2,1},{1,0,-1},{1,0,1}};
            for(int[] face:faces){int fixed=face[0],a=face[1],b=3-fixed-a;float sign=face[2];
                for(int y=0;y<d;y++)for(int x=0;x<d;x++){
                    int[][] corners={{0,0},{1,0},{1,1},{0,0},{1,1},{0,1}};
                    for(int[] c:corners){float[] p=new float[3];p[fixed]=sign;p[a]=-1+2f*(x+c[0])/d;p[b]=-1+2f*(y+c[1])/d;
                        out[k++]=p[0];out[k++]=p[1];out[k++]=p[2];out[k++]=fixed==0?sign:0;out[k++]=fixed==1?sign:0;out[k++]=fixed==2?sign:0;}
                }
            }return out;
        }
        void changeMesh(int d){float[] data=makeMesh(d);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,meshVbo);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,data.length*4,floats(data),GLES30.GL_STATIC_DRAW);vertexCount=data.length/6;Geometry.Mesh mesh=new Geometry.Mesh(d);GLES30.glBindVertexArray(indexedVao);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,indexVbo);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,mesh.vertices.length*4,floats(mesh.vertices),GLES30.GL_STATIC_DRAW);replaceIndices(indexOriginal,mesh.original);replaceIndices(indexOutward,mesh.outward);indexCount=mesh.original.length;GLES30.glBindVertexArray(0);checkGL("mesh");}
        void applySettings(){
            int r=resolutionChoice,o=objectChoice,d=detailChoice,l=lightChoice,b=baseChoice,m=multChoice;
            if(r==resApplied&&o==objApplied&&d==detailApplied&&l==lightApplied&&b==baseApplied&&m==multApplied)return;
            boolean recreate=r!=resApplied,meshChange=d!=detailApplied;
            if(pipeTesting)finishPipeTest("resolution, objects, mesh, lights, base or multiplier changed");stopDual();resetQueue();
            resApplied=r;objApplied=o;detailApplied=d;lightApplied=l;baseApplied=b;multApplied=m;
            objectCount=OBJECTS[o];meshDetail=DETAIL[d];lightCount=LIGHTS[l];baseFps=BASE[b];multiplier=m+2;
            if(meshChange)changeMesh(meshDetail);
            if(recreate)allocateTargets();
            loadCalibration();appliedShader=-1;
            history=false;phase=0;lastMode=-1;nextDue=lastEmit=0;clock.reset();resetLive();over=under=0;tier=0;policy.reset();intervalN=intervalPos=0;benchmark="";
        }
        void probeTimer(){
            timerSupported=false;queryId=0;String ex=GLES30.glGetString(GLES30.GL_EXTENSIONS);
            if(ex==null||!ex.contains("GL_EXT_disjoint_timer_query"))return;
            int[] q=new int[1];GLES30.glGenQueries(1,q,0);queryId=q[0];
            GLES30.glBeginQuery(TIME_ELAPSED,queryId);
            if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){GLES30.glDeleteQueries(1,q,0);queryId=0;return;}
            GLES30.glEndQuery(TIME_ELAPSED);GLES30.glFinish();
            timerSupported=GLES30.glGetError()==GLES30.GL_NO_ERROR;
            java.util.Arrays.fill(pending,false);liveActive=-1;if(timerSupported)GLES30.glGenQueries(QN,liveQuery,0);
        }
        void resetLive(){activeEpoch++;realGpu=fgGpu=0;realSamples=fgSamples=0;cadence=0;policy.reset();}
        void pollLive(){
            if(!timerSupported)return;
            GLES30.glGetIntegerv(GPU_DISJOINT,disjointValue,0);
            if(disjointValue[0]!=0){resetLive();for(int j=0;j<QN;j++)if(pending[j])liveEpoch[j]=-1;}
            for(int j=0;j<QN;j++)if(pending[j]){
                GLES30.glGetQueryObjectuiv(liveQuery[j],GLES30.GL_QUERY_RESULT_AVAILABLE,queryValue,0);
                if(queryValue[0]==0)continue;
                GLES30.glGetQueryObjectuiv(liveQuery[j],GLES30.GL_QUERY_RESULT,queryValue,0);pending[j]=false;
                double ms=Integer.toUnsignedLong(queryValue[0])/1e6;
                if(liveEpoch[j]!=activeEpoch||disjointValue[0]!=0||ms<=0||ms>500)continue;
                if(livePhase[j]==0){realGpu=realSamples==0?ms:realGpu*.85+ms*.15;realSamples++;}
                else{fgGpu=fgSamples==0?ms:fgGpu*.85+ms*.15;fgSamples++;}
            }
            if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){timerSupported=false;resetLive();}
        }
        void beginLive(boolean real){
            liveActive=-1;if(!timerSupported||(!liveTrusted&&!pipeTesting)||!appliedLiveTimer)return;
            for(int j=0;j<QN;j++)if(!pending[j]){
                GLES30.glBeginQuery(TIME_ELAPSED,liveQuery[j]);if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){timerSupported=false;resetLive();return;}
                liveActive=j;liveEpoch[j]=activeEpoch;livePhase[j]=real?0:1;return;
            }
        }
        void endLive(){if(liveActive>=0){GLES30.glEndQuery(TIME_ELAPSED);pending[liveActive]=true;liveActive=-1;}}
        void lightUniforms(float t){
            if(activeVariant<3&&(activeVariant!=1||!cpuLights))return;
            if(!lightColorsReady){
                for(int j=0;j<64;j++){int k=j*4;lightColor[k]=.09f+.04f*(float)Math.sin(j);lightColor[k+1]=.09f+.04f*(float)Math.sin(j+2);lightColor[k+2]=.09f+.04f*(float)Math.sin(j+4);lightColor[k+3]=0;}
                lightColorsReady=true;
            }
            if(t!=lightTime){for(int j=0;j<64;j++){int k=j*4;float a=j*2.41f+t*.45f;lightPos[k]=(float)Math.sin(a)*9;lightPos[k+1]=3.5f+(float)Math.sin(j);lightPos[k+2]=(float)Math.cos(a)*9;lightPos[k+3]=0;}lightTime=t;}
            int loc=u(scene,"lightPos[0]"),col=u(scene,"lightColor[0]");if(loc>=0)GLES30.glUniform4fv(loc,lightCount,lightPos,0);if(col>=0)GLES30.glUniform4fv(col,lightCount,lightColor,0);
        }
        String profileKey(){return "v19:"+renderer+":"+driverVersion+":"+tw+"x"+th+":"+objectCount+":"+meshDetail+":"+lightCount+":"+baseFps+":"+multiplier+":"+stress;}
        void loadCalibration(){
            calibrationKey=profileKey();
            android.content.SharedPreferences p=owner.getSharedPreferences("gpu_calibration_v19",0);
            android.content.SharedPreferences old=owner.getSharedPreferences("gpu_calibration_v18",0);
            android.content.SharedPreferences older=owner.getSharedPreferences("gpu_calibration_v17",0);
            String oldKey="v18:"+calibrationKey.substring(4),olderKey="v17:"+calibrationKey.substring(4);
            calibratedVariant=Math.max(0,Math.min(5,p.getInt(calibrationKey,old.getInt(oldKey,older.getInt(olderKey,3)))));
            calibratedGeom=Math.max(0,Math.min(3,p.getInt(calibrationKey+":geo",0)));
            liveTrusted=p.getBoolean(calibrationKey+":timer",old.getBoolean(oldKey+":timer",older.getBoolean(olderKey+":timer",false)));
        }
        int programFor(int kind){if(activeVariant>=4&&kind!=0)return kind==1?depthFG:activeVariant==4?depthSR:fusedSR;return activeVariant==0?legacyProgram:activeVariant==1?universalProgram:activeVariant==2?specGLSL[kind]:specCPU[kind];}
        void applyPerf(){
            if(!profileKey().equals(calibrationKey)){loadCalibration();appliedShader=-1;}
            int chosen=wantShader==0?calibratedVariant:wantShader-1;
            int geo=wantGeom==0?(chosen==3?calibratedGeom:0):wantGeom-1;if(geo==3&&!compactAvailable)geo=2;if(!instancing)geo=0;
            if(appliedGeom==wantGeom&&activeGeom==geo&&appliedLiveTimer==wantLiveTimer&&appliedShader==wantShader&&activeVariant==chosen&&cpuLights==wantCpuLights&&fastGather==wantFastGather&&appliedPace==wantPace&&dynamicSR==wantDynamicSR)return;
            if(activeVariant!=chosen||activeGeom!=geo){stopDual();activeVariant=chosen;activeGeom=geo;history=false;resetQueue();}
            appliedGeom=wantGeom;appliedLiveTimer=wantLiveTimer;
            appliedShader=wantShader;
            cpuLights=wantCpuLights;fastGather=wantFastGather;appliedPace=wantPace;newPace=appliedPace!=2;dynamicSR=wantDynamicSR;
            if(!dynamicSR&&tier>2)tier=2;
            clock.reset();nextDue=0;resetLive();
        }
        void checkGL(String stage){int error=GLES30.glGetError();if(error!=GLES30.GL_NO_ERROR)throw new IllegalStateException(stage+" GL 0x"+Integer.toHexString(error));}
        int visible(Target t){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,t.f);GLES30.glReadBuffer(GLES30.GL_COLOR_ATTACHMENT0);
            ByteBuffer data=ByteBuffer.allocateDirect(t.w*t.h*4);GLES30.glReadPixels(0,0,t.w,t.h,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,data);checkGL("pixel self-test");
            int changed=0;for(int k=0;k<t.w*t.h;k++){int p=k*4;if(Math.abs((data.get(p)&255)-11)+Math.abs((data.get(p+1)&255)-19)+Math.abs((data.get(p+2)&255)-31)>8)changed++;}
            return changed*100/(t.w*t.h);
        }
        void testGeometry(){
            render(nativeT,0,0,0,0,0,null,null,0,0,0,0);
            int err=GLES30.glGetError();
            if(err==GLES30.GL_NO_ERROR)coverage=visible(nativeT);else coverage=0;
            if(coverage<2){
                for(int k=0;k<16&&GLES30.glGetError()!=GLES30.GL_NO_ERROR;k++){}
                instancing=false;render(nativeT,0,0,0,0,0,null,null,0,0,0,0);
                checkGL("non-instanced scene");coverage=visible(nativeT);
            }
            if(coverage<2)throw new IllegalStateException("Scene self-test: no geometry ("+coverage+"%) "+renderer);
        }
        float[] matrix(float t,float a){float[] v=viewMatrix,p=projectionMatrix,vp=combinedMatrix;float ang=.25f*t+a;
            float radius=17;Matrix.setLookAtM(v,0,(float)Math.sin(ang)*radius,9.4f,(float)Math.cos(ang)*radius,0,1,0,0,1,0);
            Matrix.perspectiveM(p,0,53,tw/(float)th,.3f,85);Matrix.multiplyMM(vp,0,p,0,v,0);return vp;}
        int u(int p,String n){java.util.HashMap<String,Integer> map=uniformMaps.get(p);if(map==null){map=new java.util.HashMap<>();uniformMaps.put(p,map);}Integer v=map.get(n);if(v==null){v=GLES30.glGetUniformLocation(p,n);map.put(n,v);}return v;}
        void i(String n,int v){GLES30.glUniform1i(u(scene,n),v);}
        void f(String n,float v){GLES30.glUniform1f(u(scene,n),v);}
        void v2(String n,float x,float y){GLES30.glUniform2f(u(scene,n),x,y);}
        void sampler(String n,int unit,int t){GLES30.glActiveTexture(GLES30.GL_TEXTURE0+unit);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,t==0?dummyTex:t);i(n,unit);}
        void render(Target dst,int kind,float now,float angle,float prev,float prevAngle,Target hist,Target lr,float jx,float jy,float pjx,float pjy){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,dst.f);GLES30.glViewport(0,0,dst.w,dst.h);
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);GLES30.glDepthMask(true);GLES30.glDepthFunc(GLES30.GL_LESS);
            GLES30.glClearBufferfv(GLES30.GL_COLOR,0,clearColor,0);
            GLES30.glClearBufferfv(GLES30.GL_COLOR,1,clearId,0);
            GLES30.glClearBufferfv(GLES30.GL_DEPTH,0,clearDepth,0);
            if(transformCache!=null)transformCache.prepare(now,prev,hist!=null&&kind!=0);
            scene=transformCache==null?programFor(kind):transformCache.programs[kind];GLES30.glUseProgram(scene);
            float[] currentMatrix=matrix(now,angle);GLES30.glUniformMatrix4fv(u(scene,"vp"),1,false,currentMatrix,0);
            if(activeGeom==3&&compactAvailable)Geometry.planes(currentMatrix,kind==0?jx:0,kind==0?jy:0,frustumPlanes);
            GLES30.glUniformMatrix4fv(u(scene,"oldVP"),1,false,matrix(prev,prevAngle),0);
            f("t",now);f("oldT",prev);i("kind",kind);i("lightCount",lightCount);i("cpuLights",cpuLights?1:0);i("fastGather",fastGather?1:0);lightUniforms(now);i("valid",hist!=null?1:0);v2("jitter",kind==0?jx:0,kind==0?jy:0);v2("oldJitter",pjx,pjy);
            v2("lrJitter",jx,jy);v2("size",dst.w,dst.h);
            // Bind only non-target textures. Invalid-history paths never sample these.
            sampler("histColor",0,hist==null?0:hist.c);sampler("histDepth",1,hist==null?0:hist.d);sampler("histId",2,hist==null?0:hist.id);
            sampler("lrColor",3,lr==null?0:lr.c);sampler("lrDepth",4,lr==null?0:lr.d);sampler("lrId",5,lr==null?0:lr.id);
            int g=instancing?activeGeom:0;if(g==3&&!compactAvailable)g=2;int count=objectCount;
            GLES30.glUniform1i(u(scene,"useUniformId"),instancing?0:1);
            if(g==0){
                GLES30.glDisable(GLES30.GL_CULL_FACE);GLES30.glBindVertexArray(vao);
                if(instancing)GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES,0,vertexCount,count);
                else {GLES30.glDisableVertexAttribArray(2);GLES30.glVertexAttrib1f(2,0);for(int k=0;k<objectCount;k++){GLES30.glUniform1i(u(scene,"drawId"),k);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,vertexCount);}GLES30.glEnableVertexAttribArray(2);}
            }else{
                GLES30.glBindVertexArray(indexedVao);
                if(g>=2){GLES30.glEnable(GLES30.GL_CULL_FACE);GLES30.glCullFace(GLES30.GL_BACK);GLES30.glFrontFace(GLES30.GL_CCW);}else GLES30.glDisable(GLES30.GL_CULL_FACE);
                if(g==3){
                    count=Geometry.compact(centers,objectCount,frustumPlanes,visibleIds);
                    visibleBuffer.clear();visibleBuffer.put(visibleIds,0,count).position(0);
                    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,compactVbo);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,Geometry.MAX*4,null,GLES30.GL_STREAM_DRAW);GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER,0,count*4,visibleBuffer);
                }else GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,instanceVbo);
                GLES30.glVertexAttribPointer(2,1,GLES30.GL_FLOAT,false,4,0);
                if(transformCache!=null)transformCache.bind();
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER,g==1?indexOriginal:indexOutward);
                GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES,indexCount,GLES30.GL_UNSIGNED_SHORT,0,count);
                GLES30.glDisable(GLES30.GL_CULL_FACE);
            }
            lastVisible=count;submittedSum+=count;possibleSum+=objectCount;visibilityDraws++;
        }
        void show(Target t,int x,int y,int width,int height){showTexture(t.c,t.w,t.h,x,y,width,height);}
        void showTexture(int tex,int texW,int texH,int x,int y,int width,int height){showCropped(tex,texW,texH,texW,texH,x,y,width,height);}
        void showCropped(int tex,int texW,int texH,int cropW,int cropH,int x,int y,int width,int height){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);int fitW=Math.min(width,Math.round(height*texW/(float)texH)),fitH=Math.min(height,Math.round(width*texH/(float)texW));GLES30.glViewport(x+(width-fitW)/2,y+(height-fitH)/2,fitW,fitH);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glUseProgram(blit);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,tex);GLES30.glUniform1i(u(blit,"image"),0);GLES30.glUniform2f(u(blit,"crop"),cropW/(float)texW,cropH/(float)texH);GLES30.glBindVertexArray(quadVao);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        }
        Target currentFG;
        void step(int m,float t,float a,boolean real){
            boolean compare=m==0,needLow=m!=1,needHigh=compare||m==4||m==5||m==6,needFG=compare||m==3||m==4||m==6;
            if(compare||m==1||m==6)render(nativeT,0,t,a,t,a,null,null,0,0,0,0);
            if(!needLow)return;
            if(real||!history){
                int next=1-idx;Target src=(m==4&&tier>=3)?lowReduced[next]:low[next];
                float jx=needHigh?((jitterSequence%2==0?.25f:-.25f)*2/src.w):0,jy=needHigh?((jitterSequence%4<2?.25f:-.25f)*2/src.h):0;jitterSequence++;
                render(src,0,t,a,t,a,null,null,jx,jy,0,0);
                if(needHigh)render(high[next],2,t,a,realTime,realYaw,history?high[idx]:null,src,jx,jy,0,0);
                lastLow=src;
                idx=next;realTime=t;realYaw=a;oldJx=jx;oldJy=jy;history=true;reals++;
            }else if(needFG){
                if(compare||m==3)render(fgL,1,t,a,realTime,realYaw,lastLow,null,0,0,oldJx,oldJy);
                if(needHigh){currentFG=tier==0?fgH:tier==1?fg875:fg75;render(currentFG,1,t,a,realTime,realYaw,high[idx],null,0,0,0,0);}
            }
        }
        void drawViews(int m,boolean real){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glViewport(0,0,w,h);GLES30.glClearColor(.035f,.055f,.085f,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
            if(m==0){int a=w/2,b=h/2;show(nativeT,0,b,a,h-b);show(lastLow,a,b,w-a,h-b);show(real?lastLow:fgL,0,0,a,b);show(real?high[idx]:currentFG,a,0,w-a,b);}
            else if(m==1)show(nativeT,0,0,w,h);
            else if(m==2)show(lastLow,0,0,w,h);
            else if(m==3)show(real?lastLow:fgL,0,0,w,h);
            else if(m==5)show(high[idx],0,0,w,h);
            else if(m==6)showError(real?high[idx]:currentFG);
            else show(real?high[idx]:currentFG,0,0,w,h);
        }
        void showError(Target target){
            int fw=Math.min(w,Math.round(h*target.w/(float)target.h)),fh=Math.min(h,Math.round(w*target.h/(float)target.w));
            GLES30.glViewport((w-fw)/2,(h-fh)/2,fw,fh);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glUseProgram(errorBlit);GLES30.glBindVertexArray(quadVao);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,nativeT.c);GLES30.glUniform1i(u(errorBlit,"referenceImage"),0);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,target.c);GLES30.glUniform1i(u(errorBlit,"image"),1);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        }
        int frameMultiplier(){return rateTesting?Math.min(4,testStage+2):multiplier;}
        double outputRate(){return Math.min(Math.max(30,frameRefresh()),baseFps*frameMultiplier());}
        void adjust(long n,double dt,boolean real,int m){
            if(!real)return;
            int maxTier=(m==4&&dynamicSR)?3:2;
            if(tier>maxTier){tier=maxTier;resetLive();}
            if(!automatic||(m!=4&&m!=0&&m!=6)){if(tier!=0){tier=0;resetLive();}return;}
            double budget=1000.0*multiplier/outputRate();
            boolean measured=liveTrusted&&appliedLiveTimer&&activeGeom==calibratedGeom&&activeVariant==calibratedVariant&&realSamples>=4&&fgSamples>=4;
            // Four-way is not a proxy for isolated performance; its combined timings are only used in that mode.
            double ratio=cadence>0?cadence/(budget/multiplier):1;
            double load=measured?(realGpu+fgGpu*(multiplier-1))/budget:Math.max(.76,.80+(ratio-1)*1.3);
            int next=policy.choose(tier,maxTier,n,load,owner.thermal,stress,measured||dt>0);
            if(next!=tier){tier=next;changes++;lastSwitch=n;resetLive();policy.switched(n);}
        }
        String pipeSignature(){return profileKey()+":"+mode+":"+wantShader+":"+wantGeom+":"+wantPace+":"+automatic+":"+wantLiveTimer+":"+wantDynamicSR+":"+wantGrid+":"+wantAdaptiveFG+":"+wantSharedMeta+":"+wantTransformCache+":"+wantValidation;}
        float frameRefresh(){return pipeTesting?testRefresh:owner.refresh;}
        float frameYaw(){return pipeTesting?testYaw:yaw;}
        void resetQueue(){
            for(Snapshot q:snapshots)if(q!=null)q.clearFence();
            queue.reset();presentClock.reset();queueStarted=false;simNext=0;pipeLive.reset();vsyncLive.reset();liveDiagnostics=null;
        }
        void freeSnapshots(){resetQueue();for(int i=0;i<snapshots.length;i++)if(snapshots[i]!=null){snapshots[i].free();snapshots[i]=null;}snapshotW=snapshotH=0;}
        void ensureSnapshots(){
            if(snapshotW==tw&&snapshotH==th&&snapshots[2]!=null)return;
            freeSnapshots();for(int i=0;i<3;i++)snapshots[i]=new Snapshot(tw,th);
            snapshotW=tw;snapshotH=th;checkGL("queue allocate");
        }
        void switchPipe(int p,long n){
            if(activePipe==p)return;
            stopDual();resetQueue();contentSerial=0;presentProbe.reset();activePipe=p;history=false;phase=0;nextDue=lastEmit=0;clock.reset();resetLive();
            intervalN=intervalPos=0;frames=reals=callbacks=late=shortFrames=0;reportStart=n;
        }
        void beginSuite(long n){
            suiteRequested=false;finalReport="";suite=new AutoSuite();suitePreparing=true;suiteCooling=false;suiteLaunch=false;suiteSince=n;suiteUiAt=0;suiteBattery=owner.batteryTemp;suiteLog.setLength(0);baselineValidation=sharedValidation=null;sharedExact=cacheExact=false;
            suiteSavedInts=new int[]{mode,resolutionChoice,objectChoice,detailChoice,lightChoice,baseChoice,multChoice,wantShader,wantGeom,wantPace,wantPipe};
            suiteSavedBools=new boolean[]{automatic,stress,wantLiveTimer,wantDynamicSR,wantGrid,wantAdaptiveFG,wantSharedMeta,wantCpuLights,wantFastGather};
            suiteLog.append("Device: ").append(Build.MODEL).append(" | GPU ").append(renderer).append(" | Android ").append(Build.VERSION.RELEASE).append("\nPreset: SR+FG | 2400x1080 | 4096 objects | mesh 2 | 48 lights | 30 base | Stress on | Spec CPU | Backface | Grid | Timer on | FG fixed\n");
            stopDual();resetQueue();activePipe=-1;pipeTestRequested=soakRequested=rateRequested=loadRequested=enduranceRequested=false;strictRequested=benchRequested=false;
        }
        void configureSuite(){
            mode=4;resolutionChoice=3;objectChoice=2;detailChoice=1;lightChoice=3;baseChoice=0;multChoice=suite.load()?0:2;
            wantShader=4;wantGeom=3;wantPace=0;wantPipe=0;automatic=suite.load();stress=true;wantLiveTimer=true;wantDynamicSR=true;wantGrid=true;wantAdaptiveFG=false;wantSharedMeta=suite.shared()&&(!suite.load()||sharedExact);wantTransformCache=suite.cache()&&(!suite.load()||cacheExact&&sharedExact);wantValidation=!suite.load();wantCpuLights=true;wantFastGather=false;
            suiteLog.append("\n--- ").append(AutoSuite.NAMES[suite.stage]).append(" ---\nActual Meta ").append(wantSharedMeta?"shared":"private").append(" | GPU cache ").append(wantTransformCache?"on":"off").append("\nStart battery ").append(owner.batteryTemp<0?"n/a":String.format(Locale.US,"%.1f C",owner.batteryTemp/10f)).append("\n");
            if(suite.load())loadRequested=true;else soakRequested=true;
            suiteLaunch=true;suitePreparing=false;suiteCooling=false;
        }
        void finishSuite(String reason){
            if(suite==null)return;
            boolean complete=reason.equals("Complete");
            String data="MobFGSR AutoSuite v28 | "+reason+" | completed "+Math.min(suite.stage,AutoSuite.SECONDS.length)+"/"+AutoSuite.SECONDS.length+"\n"+suiteLog;
            suite=null;wantTransformCache=wantValidation=false;baselineValidation=sharedValidation=null;suitePreparing=suiteCooling=suiteLaunch=false;suiteRequested=suiteCancel=false;finalReport=data;
            stopDual();resetQueue();activePipe=-1;history=false;phase=0;clock.reset();nextDue=lastEmit=0;
            if(suiteSavedInts!=null){int[] a=suiteSavedInts;mode=a[0];resolutionChoice=a[1];objectChoice=a[2];detailChoice=a[3];lightChoice=a[4];baseChoice=a[5];multChoice=a[6];wantShader=a[7];wantGeom=a[8];wantPace=a[9];wantPipe=a[10];}
            if(suiteSavedBools!=null){boolean[] a=suiteSavedBools;automatic=a[0];stress=a[1];wantLiveTimer=a[2];wantDynamicSR=a[3];wantGrid=a[4];wantAdaptiveFG=a[5];wantSharedMeta=a[6];wantCpuLights=a[7];wantFastGather=a[8];}
            pipelineReport="";owner.suiteFinished(data,complete);
        }
        void suiteStageFinished(String reason,String report){
            suiteLog.append(report).append("\n");
            if(!reason.equals("Complete")){finishSuite(reason);return;}
            if(!suite.advance()){finishSuite("Complete");return;}
            suiteCooling=true;suiteSince=System.nanoTime();suiteUiAt=0;
        }
        boolean suiteTick(long n){
            if(suiteRequested&&suite==null)beginSuite(n);
            if(suite==null)return false;
            if(suiteCancel||AutoSuite.unsafe(owner.thermal,owner.batteryTemp)){
                String reason=suiteCancel?"Cancelled":"Stopped: thermal/battery safety limit";
                if(pipeTesting)finishPipeTest(reason);else finishSuite(reason);return true;
            }
            if(!suitePreparing&&!suiteCooling)return false;
            long elapsed=Math.max(0,(n-suiteSince)/1000000000L);
            if(suitePreparing&&owner.refresh>=118){configureSuite();return false;}
            if(suitePreparing&&elapsed>=8){finishSuite("Stopped: 120 Hz not available; observed "+owner.refresh+" Hz");return true;}
            if(suiteCooling&&AutoSuite.cool(elapsed,owner.thermal,owner.batteryTemp,suiteBattery)){configureSuite();return false;}
            if(suiteCooling&&elapsed>=90){
                if(owner.thermal>1){finishSuite("Stopped: insufficient cooling");return true;}
                suiteLog.append("Cooling limit reached; battery temperatures differ, comparison may be confounded.\n");configureSuite();return false;
            }
            if(n-suiteUiAt>=1000000000L){
                suiteUiAt=n;owner.report(suitePreparing?"Preparing 120 Hz":"Cooling between tests");
                owner.banner(suitePreparing?"Подготовка 120 Гц • "+elapsed+" / 8 с":"Охлаждение • этап "+(suite.stage+1)+"/"+AutoSuite.SECONDS.length+" • "+elapsed+" / 90 с",AutoSuite.progress(suite.stage,0));
            }
            blankBenchmarkScreen();return true;
        }
        void testBanner(long n){
            if(!pipeTesting)return;
            double elapsed=Math.max(0,(n-(measuring?testMeasureStart:testStageStart))*1e-9);
            int duration=measuring?(enduranceTesting?180:loadTesting?15:soakTesting?60:8):3;
            double stageElapsed=measuring?(loadTesting?loadStage*15+elapsed:elapsed):0;
            String label=suite!=null?"Автотест "+(suite.stage+1)+"/"+AutoSuite.SECONDS.length+" • "+AutoSuite.NAMES[suite.stage]:enduranceTesting?"Endurance":loadTesting?"Load "+(loadStage+1)+"/3":rateTesting?"Rate "+(testStage+1)+"/5":soakTesting?"Stability":"Pipe A/B "+(testStage+1)+"/3";
            String step=dual!=null&&!dual.initialized&&wantValidation?"Проверка 12 кадров":measuring?(loadTesting?new String[]{"Норма","Нагрузка ×3","Восстановление"}[loadStage]:"Измерение"):"Прогрев / подготовка";
            long passed=Math.min(duration,(long)elapsed),left=Math.max(0,duration-passed);
            int progress=suite!=null?AutoSuite.progress(suite.stage,stageElapsed):(int)Math.min(1000,1000*elapsed/duration);
            owner.banner(label+"\n"+step+" • "+passed+"/"+duration+" с • осталось "+left+" с",progress);
        }
        void finishPipeTest(String reason){
            if(suite!=null&&dual!=null&&!suite.load()){
                ImageValidation v=dual.validation;
                if(suite.stage==0){baselineValidation=v;suiteLog.append("Validation baseline: ").append(v==null?"unavailable":"12 deterministic RGBA frames captured").append("\n");}
                else if(suite.stage==1){sharedValidation=v;sharedExact=ImageValidation.exact(baselineValidation,v);suiteLog.append("Private vs Shared: ").append(ImageValidation.compare(baselineValidation,v)).append(" | exact gate ").append(sharedExact?"PASS":"FAIL").append("\n");}
                else if(suite.stage==2){cacheExact=ImageValidation.exact(sharedValidation,v);suiteLog.append("Shared vs Cached: ").append(ImageValidation.compare(sharedValidation,v)).append(" | exact gate ").append(cacheExact?"PASS":"FAIL").append("\n");}
            }
            String partial=!reason.equals("Complete")&&measuring? "\nPartial stage (not complete) | "+pipeTrial.report(Math.max(.001,(System.nanoTime()-testMeasureStart)*1e-9),activePipe>0)+gpuDescription()+"\n"+vsyncTrial.report():"";
            boolean soak=soakTesting,load=loadTesting,rate=rateTesting,endurance=enduranceTesting;boolean keep=suite==null&&soak&&!rate&&reason.equals("Complete")&&wantPipe==0&&dual!=null&&activePipe==5;
            pipeTesting=false;soakTesting=false;loadTesting=false;rateTesting=false;rateQuality=false;enduranceTesting=false;pipeCancel=false;pipeTestRequested=false;soakRequested=false;loadRequested=false;rateRequested=false;enduranceRequested=false;measuring=false;
            StringBuilder b=new StringBuilder((endurance?"Production endurance v28":rate?"Rate sweep v28":load?"Adaptive load v28":soak?"Production stability v28":"Dual Pipeline A/B v28")+" | "+reason);
            b.append(String.format(Locale.US," | %s | refresh reference %.2f Hz",endurance?"180s full quality 120 target":rate?"60/90/120; 120 depth comparison":load?"45s load test":soak?"60s test":"stage "+(testStage+1)+"/3",testRefresh));
            for(int i=0;i<(load?3:testResults.length);i++){String result=load?loadResults[i]:testResults[i];if(result!=null)b.append("\n").append(result);}
            if(endurance){b.append("\n").append(enduranceLog);b.append(String.format(Locale.US,"Thermal range %s..%s | battery range %s..%s C",endThermalMax<0?"n/a":Integer.toString(endThermalMin),endThermalMax<0?"n/a":Integer.toString(endThermalMax),endBatteryMax<0?"n/a":String.format(Locale.US,"%.1f",endBatteryMin/10f),endBatteryMax<0?"n/a":String.format(Locale.US,"%.1f",endBatteryMax/10f)));}
            b.append(partial);b.append("\nProducer retained: ").append(keep?"yes":"no");
            if(rate)b.append("\nQuality: offline full-resolution Spec CPU using matching geometry against legacy native, two scene samples per synthetic offset; not capture of the live Dual output. 90 FPS on 120 Hz necessarily uses mixed slot intervals; callback late/short bounds account for these. Same offline x4 quality applies to all three 120 FPS queue strategies (not measured again).");
            b.append("\nCamera angle and reference refresh held constant across stages; observed refresh range reported (large changes may confound comparisons).\nSubmission timestamps are GL callback times, not physical display timestamps. Queue age is render-start to selected callback, not touch-to-photon latency. Dual uses shared EGL context, direct render-to-texture and producer/consumer fences. Choreographer timestamps schedule selection; EGL display present is reported separately where supported. Display timestamps are not touch-to-photon measurements. VSync selection and callback lag are separate metrics.");
            pipelineReport=b.toString();owner.report(pipelineReport);
            if(keep){dual.releaseCamera();}else{stopDual();resetQueue();activePipe=-1;history=false;phase=0;clock.reset();nextDue=lastEmit=0;}
            if(suite!=null)suiteStageFinished(reason,pipelineReport);else{finalReport=pipelineReport;owner.banner(reason.equals("Complete")?"ГОТОВО — нажмите «Отчёт»":"ОСТАНОВЛЕНО — нажмите «Отчёт»",reason.equals("Complete")?1000:0);}
        }
        void updatePipeTest(long n){
            if((pipeTestRequested||soakRequested||loadRequested||rateRequested||enduranceRequested)&&!pipeTesting){
                boolean endurance=enduranceRequested,rate=rateRequested&&!endurance,load=loadRequested&&!rate&&!endurance,soak=(soakRequested||load||endurance)&&!rate;pipeTestRequested=false;soakRequested=false;loadRequested=false;rateRequested=false;enduranceRequested=false;
                if(mode!=4||(!soak&&automatic)||(load&&!automatic)||(endurance&&(automatic||baseFps!=30||multiplier!=4||owner.refresh<118||wantAdaptiveFG||!wantGrid))||(rate&&(baseFps!=30||owner.refresh<118))||wantPace!=0||activeVariant!=3||dualUnavailable||!instancing){pipelineReport="Requires SR+FG, Spec CPU, Pace v15, dual support; AUTO off for A/B or Rate; Rate needs 30 base and 120 Hz; Endurance needs 30 x4, AUTO off, FG fixed, Sync grid.";return;}soakTesting=soak;loadTesting=load;rateTesting=rate;enduranceTesting=endurance;rateQuality=false;loadStage=0;java.util.Arrays.fill(loadResults,null);
                java.util.Arrays.fill(testResults,null);if(suite==null)finalReport="";pipeTesting=true;pipeCancel=false;testSignature=pipeSignature();testYaw=yaw;testRefresh=owner.refresh;testRefreshMin=testRefreshMax=testRefresh;testStage=0;testStageStart=n;measuring=false;pipeTrial.reset();vsyncTrial.reset();pipelineReport=endurance?"Endurance: 3 s warmup + 180 s measurement, 30 x4, production depth 2, full quality.":rate?"Rate sweep: 60/90/120 Dual 1, 120 Dual 2, 120 Predictive; 3 s warmup + 8 s measurement each, offline quality at x2/x3/x4.":load?"Adaptive load: 15 s normal / 15 s repeated render x3 / 15 s recovery; artificial GPU overload.":soak?"Adaptive stability: 3 s warmup + 60 s measurement.":"Dual A/B: direct / dual 1 / dual 2, 3 s warmup + 8 s measurement each.";
                stopDual();resetQueue();activePipe=-1;
            }
            if(!pipeTesting)return;
            String stop=FramePipeline.stopReason(pipeCancel,suite==null&&soakTesting&&!enduranceTesting&&owner.thermal==3?2:owner.thermal,strictRequested,benchRequested,testSignature,pipeSignature());
            if(stop!=null){finishPipeTest("Stopped: "+stop);return;}
            testRefreshMin=Math.min(testRefreshMin,owner.refresh);testRefreshMax=Math.max(testRefreshMax,owner.refresh);
            if((rateTesting||soakTesting||testStage>0)&&(dual==null||!dual.initialized)){if(dual!=null&&n-dual.createdNanos>(wantValidation?60000000000L:15000000000L)){dualUnavailable=true;finishPipeTest("Producer initialization timeout");return;}testStageStart=n;return;}
            if(!measuring&&n-testStageStart>=3000000000L){measuring=true;testMeasureStart=n;pipeTrial.reset();vsyncTrial.reset();presentProbe.reset();stageCounts=dual==null?null:dual.counts();stageDiagnostics=dual==null?null:dual.diagnostics();if(enduranceTesting){endThermalMin=99;endThermalMax=-1;endBatteryMin=9999;endBatteryMax=-1;endChunk=0;endShown=endMissed=endRepeat=0;endChunkStart=n;enduranceLog.setLength(0);}}
            if(enduranceTesting&&measuring){
                if(owner.thermal>=0){endThermalMin=Math.min(endThermalMin,owner.thermal);endThermalMax=Math.max(endThermalMax,owner.thermal);}
                if(owner.batteryTemp>=0){endBatteryMin=Math.min(endBatteryMin,owner.batteryTemp);endBatteryMax=Math.max(endBatteryMax,owner.batteryTemp);}
                if(n-endChunkStart>=30000000000L||(endChunk<6&&n-testMeasureStart>=180000000000L&&n-endChunkStart>=1000000000L)){
                    double elapsed=(n-endChunkStart)*1e-9;
                    enduranceLog.append(String.format(Locale.US,"Segment %d | %.1f s | submitted %.2f/s | repeats %d | skipped slots %d | battery %.1f C\n",++endChunk,elapsed,(pipeTrial.shown-endShown)/elapsed,pipeTrial.repeat-endRepeat,pipeTrial.missed-endMissed,owner.batteryTemp/10f));
                    endChunkStart=n;endShown=pipeTrial.shown;endRepeat=pipeTrial.repeat;endMissed=pipeTrial.missed;
                }
            }
            if(loadTesting&&measuring&&n-testMeasureStart>=15000000000L){
                double secs=(n-testMeasureStart)*1e-9;
                loadResults[loadStage]=(loadStage==0?"Normal":loadStage==1?"Artificial x3 render":"Recovery")+" | "+pipeTrial.report(secs,true)+gpuDescription()+"\n"+vsyncTrial.report()+"\n"+presentProbe.report()+"\n"+dual.distribution(stageCounts)+"\n"+dual.diagnosticReport(stageDiagnostics)+"\n"+dual.memoryReport()+" | surface "+w+"x"+h;
                if(loadStage==2){finishPipeTest("Complete");return;}
                loadStage++;dual.loadRepeat=loadStage==1?3:1;testMeasureStart=n;pipeTrial.reset();vsyncTrial.reset();presentProbe.reset();stageCounts=dual.counts();stageDiagnostics=dual.diagnostics();return;
            }
            if(!loadTesting&&measuring&&n-testMeasureStart>=(enduranceTesting?180000000000L:soakTesting?60000000000L:8000000000L)){
                double seconds=(n-testMeasureStart)*1e-9;
                testResults[testStage]=(rateTesting?(30*frameMultiplier())+" FPS FG x"+frameMultiplier()+" | "+(testStage==3?"Dual 2":testStage==4?"Predictive":"Dual 1"):soakTesting?"Production":testStage==0?"Direct":testStage==1?"Dual 1":"Dual 2")+" | "+pipeTrial.report(seconds,rateTesting||soakTesting||testStage!=0)+String.format(Locale.US," | refresh %.2f..%.2f Hz",testRefreshMin,testRefreshMax)+gpuDescription()+(dual==null?"":"\n"+vsyncTrial.report()+"\nMeasured stage "+dual.distribution(stageCounts)+"\n"+dual.diagnosticReport(stageDiagnostics)+"\n"+dual.memoryReport()+" | surface "+w+"x"+h)+"\n"+presentProbe.report();
                if(rateTesting&&testStage<3){stopDual();resetQueue();activePipe=-1;rateQuality=true;rateQualityIndex=0;measuring=false;java.util.Arrays.fill(rateMse,0);java.util.Arrays.fill(rateSsim,0);return;}
                if(rateTesting&&testStage==4){finishPipeTest("Complete");return;}
                if(soakTesting||(!rateTesting&&testStage==2)){finishPipeTest("Complete");return;}
                testStage++;testStageStart=n;testRefreshMin=testRefreshMax=owner.refresh;measuring=false;pipeTrial.reset();vsyncTrial.reset();stopDual();resetQueue();activePipe=-1;
            }
        }
        void rateQualityChunk(long n){
            String stop=FramePipeline.stopReason(pipeCancel,owner.thermal,strictRequested,benchRequested,testSignature,pipeSignature());
            if(stop!=null){finishPipeTest("Stopped during quality: "+stop);return;}
            int m=testStage+2,positions=m-1,position=rateQualityIndex%positions,sceneSample=rateQualityIndex/positions;
            int saveMult=multiplier,saveTier=tier,saveVariant=activeVariant,saveGeom=activeGeom;boolean saveStress=strictStress,saveCPU=cpuLights,saveGather=fastGather;
            try{
                multiplier=m;strictStress=stress;
                strictQualitySample(saveGeom,0,position,sceneSample);
                rateMse[position]+=qualityMse[2]/2;rateSsim[position]+=qualitySsim[2]/2;
            }finally{
                multiplier=saveMult;tier=saveTier;activeVariant=saveVariant;activeGeom=saveGeom;strictStress=saveStress;cpuLights=saveCPU;fastGather=saveGather;
                history=false;phase=0;
            }
            rateQualityIndex++;blankBenchmarkScreen();
            owner.report("Rate "+(30*m)+" FPS: offline quality "+rateQualityIndex+"/"+(2*positions));owner.banner("Rate "+(testStage+1)+"/5 • проверка качества "+rateQualityIndex+"/"+(2*positions),(int)(1000.0*rateQualityIndex/(2*positions)));
            if(rateQualityIndex==2*positions){
                StringBuilder out=new StringBuilder(testResults[testStage]);
                for(int i=0;i<positions;i++)out.append(String.format(Locale.US,"\nFG offset %d/%d: %.2f dB / %.4f SSIM",i+1,m,psnr(rateMse[i]),rateSsim[i]));
                testResults[testStage]=out.toString();rateQuality=false;
                testStage++;testStageStart=System.nanoTime();testRefreshMin=testRefreshMax=owner.refresh;pipeTrial.reset();vsyncTrial.reset();resetQueue();activePipe=-1;
            }
        }
        String gpuDescription(){
            if(dual!=null)return dual.gpuRealSamples>0&&dual.gpuFGSamples>0?String.format(Locale.US," | producer GPU %.2f / %.2f ms",dual.gpuReal,dual.gpuFG):" | producer GPU n/a";
            return appliedLiveTimer&&timerSupported&&realSamples>0&&fgSamples>0?String.format(Locale.US," | GPU %.2f / %.2f ms",realGpu,fgGpu):" | GPU n/a";
        }
        void stopDual(){if(dual!=null){dual.close();dual=null;}owner.setVsyncDriven(false);dualSignature="";dualPending=0;dualLastPresent=0;}
        void pauseDual(){if(pipeTesting)finishPipeTest("Activity paused");else if(suite!=null)finishSuite("Activity paused");else if(suiteRequested){suiteRequested=false;finalReport="MobFGSR AutoSuite v28 | Activity paused before start";owner.suiteFinished(finalReport,false);}stopDual();activePipe=-1;presentProbe.surfaceChanged();}
        void dualFrame(long n,long period){
            owner.setVsyncDriven(wantGrid);
            String key=pipeSignature()+":"+activeVariant+":"+activeGeom+":"+period+":"+activePipe;
            if(dual!=null&&!key.equals(dualSignature)){stopDual();resetQueue();}
            if(dual==null){dual=new DualPipeline(this,activePipe-2,period);dualSignature=key;}
            DualPipeline.Tick t=dual.tick(owner.vsyncTime);dualPending=t.pending;
            vsyncLive.add(n,t.vsync,t.shown,t.repeat,t.missed);if(pipeTesting&&measuring)vsyncTrial.add(n,t.vsync,t.shown,t.repeat,t.missed);
            frames+=t.generated;reals+=t.real;pipeLive.generated+=t.generated;pipeLive.real+=t.real;
            if(pipeTesting&&measuring){pipeTrial.generated+=t.generated;pipeTrial.real+=t.real;}
            if(t.shown){recordPresent(n,period,t.stamp);if(dualLastPresent!=0){double dt=(n-dualLastPresent)/1e6;intervals[intervalPos++%intervals.length]=dt;intervalN=Math.min(intervalN+1,intervals.length);long display=(long)(1e9/Math.max(30,frameRefresh()));if(dt>CadenceBounds.max(period,display)/1e6*1.5)late++;if(dt<CadenceBounds.min(period,display)/1e6*.75)shortFrames++;}dualLastPresent=n;}
            recordMissed(t.missed,t.repeat);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glViewport(0,0,w,h);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glClearColor(.035f,.055f,.085f,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
            if(t.texture!=0)showCropped(t.texture,tw,th,t.cropW,t.cropH,0,0,w,h);
        }
        void recordProduced(boolean real){pipeLive.produce(real);if(pipeTesting&&measuring)pipeTrial.produce(real);}
        void recordPresent(long n,long period,long stamp){contentSerial++;long display=(long)(1e9/Math.max(30,frameRefresh())),min=activePipe>=3?CadenceBounds.min(period,display):period,max=activePipe>=3?CadenceBounds.max(period,display):period;pipeLive.present(n,period,stamp,min,max);if(pipeTesting&&measuring)pipeTrial.present(n,period,stamp,min,max);}
        void recordMissed(int count,boolean underrun){
            if(count>0){pipeLive.missed+=count;pipeLive.repeat+=count;if(pipeTesting&&measuring){pipeTrial.missed+=count;pipeTrial.repeat+=count;}}
            if(underrun){pipeLive.repeat++;if(pipeTesting&&measuring)pipeTrial.repeat++;}
        }
        boolean ready(Snapshot q){
            if(q.sync==0)return false;
            int status=GLES30.glClientWaitSync(q.sync,0,0);
            if(status==GLES30.GL_WAIT_FAILED)throw new IllegalStateException("fence wait failed");
            return status==GLES30.GL_ALREADY_SIGNALED||status==GLES30.GL_CONDITION_SATISFIED;
        }
        void copySnapshot(Target t,Snapshot q,long stamp,boolean real){
            q.clearFence();
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER,t.f);GLES30.glReadBuffer(GLES30.GL_COLOR_ATTACHMENT0);
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER,q.f);
            GLES30.glBlitFramebuffer(0,0,t.w,t.h,0,0,snapshotW,snapshotH,GLES30.GL_COLOR_BUFFER_BIT,GLES30.GL_LINEAR);
            q.sync=GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE,0);if(q.sync==0)throw new IllegalStateException("fence create");
            q.stamp=stamp;q.real=real;GLES30.glFlush();checkGL("queue copy");
        }
        void noteGeneration(long n,long period,boolean real){
            double dt=lastEmit==0?0:(n-lastEmit)/1e6;lastEmit=n;
            if(dt>0&&dt<500)cadence=cadence==0?dt:cadence*.85+dt*.15;
            if(dt>0&&dt<1000){intervals[intervalPos++%intervals.length]=dt;intervalN=Math.min(intervalN+1,intervals.length);if(dt>period/1e6*1.5)late++;if(dt<period/1e6*.75)shortFrames++;
                if(n-lastSwitch<1000000000L){transitionIntervals[transPos++%transitionIntervals.length]=dt;transN=Math.min(transN+1,transitionIntervals.length);}}
            frames++;recordProduced(real);
        }
        void bufferedFrame(long n,long period){
            ensureSnapshots();
            int head=queue.peek();boolean canShow=head>=0&&ready(snapshots[head]);
            if(!queueStarted&&queue.count>=activePipe&&canShow){queueStarted=true;presentClock.reset();}
            if(queueStarted){
                int due=presentClock.due(n,period,Math.min(period/4,(long)(.35e9/Math.max(30,frameRefresh()))));
                if(due>0){
                    if(canShow){int i=queue.pop();Snapshot q=snapshots[i];q.clearFence();recordPresent(n,period,q.stamp);recordMissed(due-1,false);}
                    else recordMissed(due-1,true);
                }
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glViewport(0,0,w,h);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glClearColor(.035f,.055f,.085f,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
            if(queue.held>=0)showTexture(snapshots[queue.held].c,snapshotW,snapshotH,0,0,w,h);
            // Submit at most one producer job per callback. Fences are polled, never waited on.
            if(queue.count<activePipe){
                int slot=queue.free();if(slot<0)throw new IllegalStateException("queue slot");
                boolean real=phase==0||!history;
                double dt=lastEmit==0?0:(n-lastEmit)/1e6;if(real)adjust(n,dt,true,4);
                if(simNext==0||simNext<n-2*period)simNext=n;
                float t=(simNext-(pipeTesting?testStageStart:start))*1e-9f;simNext+=period;
                float a=frameYaw()+(stress?(float)Math.sin(t*5.2)*.65f:0);
                long submitted=System.nanoTime();beginLive(real);step(4,t,a,real);
                copySnapshot(real?high[idx]:currentFG,snapshots[slot],submitted,real);endLive();queue.push(slot);
                lastReal=real;phase=(phase+1)%multiplier;noteGeneration(n,period,real);
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);
        }
        void resetBenchState(){history=false;idx=0;phase=0;jitterSequence=0;benchFrames=0;benchWall=benchGpu=0;benchGpuValid=timerSupported;}
        void beginBench(){
            if(pipeTesting)finishPipeTest("Benchmark started");stopDual();resetQueue();
            benchmarkRunning=true;cancelBench=false;benchMode=1;savedTier=tier;tier=0;benchmark="";qualityIndex=0;qualityTotal=4*(multiplier-1);resetLive();
            java.util.Arrays.fill(phaseMse,0);java.util.Arrays.fill(phaseCount,0);
            java.util.Arrays.fill(wallTimes,0);java.util.Arrays.fill(gpuTimes,Double.NaN);java.util.Arrays.fill(qualityMse,0);java.util.Arrays.fill(qualitySsim,0);
            resetBenchState();
        }
        float benchAngle(float t){return stress?(float)Math.sin(t*5.2f)*.65f:0;}
        String benchName(){return benchMode<=5?NAMES[benchMode]:benchMode==6?"SR real phase":benchMode==7?"SR+FG synthetic phase":"Quality";}
        void warmBench(){
            history=false;idx=0;
            int mode=benchMode<=5?benchMode:4;
            for(int k=0;k<8;k++){float t=1+(k-8)/(float)(baseFps*multiplier);step(mode,t,benchAngle(t),mode==1||mode==2||mode==5||k%multiplier==0);}
            if(benchMode==7)step(4,1,benchAngle(1),true);
            GLES30.glFinish();checkGL("bench warmup");
        }
        void finishBench(boolean cancelled){
            benchmarkRunning=false;cancelBench=false;tier=savedTier;history=false;lastMode=-1;phase=0;nextDue=lastEmit=lastTick=0;clock.reset();resetLive();intervalN=intervalPos=0;frames=reals=callbacks=late=shortFrames=0;reportStart=System.nanoTime();
            if(cancelled){benchmark="Benchmark cancelled";return;}
            StringBuilder b=new StringBuilder();
            for(int m=1;m<=5;m++){if(m>1)b.append(" | ");b.append(String.format(Locale.US,"%s %.1f/s",NAMES[m],1000/wallTimes[m]));}
            b.append(String.format(Locale.US,"\nSR real %.2f ms + FG %.2f ms (isolated sync batches)",wallTimes[6],wallTimes[7]));
            if(!Double.isNaN(gpuTimes[6])&&!Double.isNaN(gpuTimes[7]))b.append(String.format(Locale.US," | GPU %.2f / %.2f ms",gpuTimes[6],gpuTimes[7]));
            else b.append(" | GPU query unavailable");
            String[] names={"Low","FG","SR+FG"};
            b.append("\nQuality ("+qualityTotal+" synthetic frames, PSNR / SSIM Y): ");
            for(int k=0;k<3;k++){if(k>0)b.append(" | ");b.append(String.format(Locale.US,"%s %.2f dB / %.3f",names[k],10*Math.log10(65025/Math.max(1e-12,qualityMse[k]/qualityTotal)),qualitySsim[k]/qualityTotal));}
            b.append("\nSR+FG PSNR by synthetic position: ");for(int k=0;k<multiplier-1;k++)b.append(String.format(Locale.US,"#%d %.2f dB  ",k+1,10*Math.log10(65025/Math.max(1e-12,phaseMse[k]/Math.max(1,phaseCount[k])))));benchmark=b.toString();owner.report(benchmark);
        }
        ByteBuffer[] readBuffers=new ByteBuffer[4];int readSlot=0;
        ByteBuffer read(Target t){GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,t.f);GLES30.glReadBuffer(GLES30.GL_COLOR_ATTACHMENT0);int slot=readSlot++&3,bytes=t.w*t.h*4;ByteBuffer b=readBuffers[slot];if(b==null||b.capacity()<bytes){b=ByteBuffer.allocateDirect(bytes);readBuffers[slot]=b;}b.clear();GLES30.glReadPixels(0,0,t.w,t.h,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,b);checkGL("quality read");return b;}
        static int clamp(int v,int max){return Math.max(0,Math.min(max-1,v));}
        static double sample(ByteBuffer b,Target t,int x,int y,int w,int h,int c){
            if(t.w==w&&t.h==h)return b.get((y*w+x)*4+c)&255;
            double sx=(x+.5)*t.w/w-.5,sy=(y+.5)*t.h/h-.5;int ix=(int)Math.floor(sx),iy=(int)Math.floor(sy);double fx=sx-ix,fy=sy-iy;
            int x0=clamp(ix,t.w),x1=clamp(ix+1,t.w),y0=clamp(iy,t.h),y1=clamp(iy+1,t.h);
            double a=b.get((y0*t.w+x0)*4+c)&255,d=b.get((y0*t.w+x1)*4+c)&255,e=b.get((y1*t.w+x0)*4+c)&255,g=b.get((y1*t.w+x1)*4+c)&255;
            return (a+(d-a)*fx)*(1-fy)+(e+(g-e)*fx)*fy;
        }
        void quality(Target ref,ByteBuffer a,Target target,int k){
            ByteBuffer b=read(target);double mse=0,ssim=0;int blocks=0;
            for(int by=0;by<ref.h;by+=8)for(int bx=0;bx<ref.w;bx+=8){
                double sx=0,sy=0,xx=0,yy=0,xy=0;int n=0;
                for(int y=by;y<Math.min(by+8,ref.h);y++)for(int x=bx;x<Math.min(bx+8,ref.w);x++){
                    double l1=0,l2=0;for(int c=0;c<4;c++){double p=a.get((y*ref.w+x)*4+c)&255,q=sample(b,target,x,y,ref.w,ref.h,c);double diff=p-q;mse+=diff*diff;double w=c==0?.2126:c==1?.7152:.0722;l1+=w*p;l2+=w*q;}
                    sx+=l1;sy+=l2;xx+=l1*l1;yy+=l2*l2;xy+=l1*l2;n++;
                }
                double mx=sx/n,my=sy/n,vx=Math.max(0,xx/n-mx*mx),vy=Math.max(0,yy/n-my*my),cov=xy/n-mx*my;
                ssim+=((2*mx*my+6.5025)*(2*cov+58.5225))/((mx*mx+my*my+6.5025)*(vx+vy+58.5225));blocks++;
            }
            qualityMse[k]+=mse/(ref.w*(double)ref.h*3);qualitySsim[k]+=ssim/blocks;
        }
        void qualityFrame(){
            history=false;idx=0;int k=qualityIndex/(multiplier-1),position=qualityIndex%(multiplier-1);jitterSequence=0;float t=k*.37f+1;
            for(int j=0;j<8;j++){float q=t+j/(float)baseFps;step(0,q,benchAngle(q),true);}
            float q=t+7/(float)baseFps+(position+1f)/(baseFps*multiplier);step(0,q,benchAngle(q),false);GLES30.glFinish();
            ByteBuffer ref=read(nativeT);quality(nativeT,ref,lastLow,0);quality(nativeT,ref,fgL,1);double before=qualityMse[2];quality(nativeT,ref,currentFG,2);phaseMse[position]+=qualityMse[2]-before;phaseCount[position]++;qualityIndex++;
        }
        void benchChunk(){
            if(cancelBench){finishBench(true);return;}
            if(benchMode==8){
                owner.report("Quality "+(qualityIndex+1)+"/"+qualityTotal+" — offline readback");
                qualityFrame();if(qualityIndex==qualityTotal)finishBench(false);return;
            }
            if(benchFrames==0){warmBench();owner.report("Bench "+benchName()+" 0/"+(benchMode<=5?BENCH_N:PHASE_N));}
            int total=benchMode<=5?BENCH_N:PHASE_N,count=Math.min(BATCH,total-benchFrames);
            boolean timed=timerSupported;
            GLES30.glFinish();long t0=System.nanoTime();
            if(timed){GLES30.glBeginQuery(TIME_ELAPSED,queryId);if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){timerSupported=false;timed=false;benchGpuValid=false;}}
            for(int i=0;i<count;i++){
                int k=benchFrames+i;float t=1+k/(float)(baseFps*multiplier),a=benchAngle(t);
                if(benchMode<=5){int m=benchMode;step(m,t,a,m==1||m==2||m==5||k%multiplier==0);}
                else if(benchMode==6)step(4,t,a,true);
                else step(4,realTime+(1+(k%(multiplier-1)))/(float)(baseFps*multiplier),benchAngle(realTime+(1+(k%(multiplier-1)))/(float)(baseFps*multiplier)),false);
            }
            if(timed)GLES30.glEndQuery(TIME_ELAPSED);
            GLES30.glFinish();double batchMs=(System.nanoTime()-t0)/1e6;benchWall+=batchMs;
            if(timed){int[] v=new int[1],disjoint=new int[1];GLES30.glGetQueryObjectuiv(queryId,GLES30.GL_QUERY_RESULT,v,0);GLES30.glGetIntegerv(GPU_DISJOINT,disjoint,0);
                long ns=Integer.toUnsignedLong(v[0]);if(GLES30.glGetError()!=GLES30.GL_NO_ERROR||disjoint[0]!=0||!StrictPlan.validTimer(ns/1e6,batchMs)){benchGpuValid=false;}else benchGpu+=ns/1e6;
            }else benchGpuValid=false;
            checkGL("bench batch");benchFrames+=count;
            if(benchFrames==total){wallTimes[benchMode]=benchWall/total;gpuTimes[benchMode]=benchGpuValid?benchGpu/total:Double.NaN;benchMode++;resetBenchState();}
            else if(benchFrames%50==0)owner.report("Bench "+benchName()+" "+benchFrames+"/"+total+" | thermal "+owner.thermal);
        }
        void blankBenchmarkScreen(){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);
            GLES30.glViewport(0,0,w,h);GLES30.glDisable(GLES30.GL_DEPTH_TEST);
            GLES30.glClearColor(.025f,.035f,.055f,1);GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
        }
        void strictTemperature(){
            int t=owner.thermal,b=owner.batteryTemp;
            if(t>=0){strictThermalMin=Math.min(strictThermalMin,t);strictThermalMax=Math.max(strictThermalMax,t);}
            if(b>=0){strictBatteryMin=Math.min(strictBatteryMin,b);strictBatteryMax=Math.max(strictBatteryMax,b);}
        }
        void beginStrict(){
            if(pipeTesting)finishPipeTest("Calibration started");stopDual();resetQueue();
            strictRunning=true;benchmarkRunning=true;strictRequested=false;benchRequested=false;cancelBench=false;
            savedGeom=activeGeom;savedTier=tier;strictCpuSaved=cpuLights;strictGatherSaved=fastGather;strictStress=stress;savedVariant=activeVariant;savedWantShader=wantShader;strictQuality=false;strictQualityIndex=0;strictWinner=0;rejectedTimers=0;
            java.util.Arrays.fill(candidateMse,Double.NaN);java.util.Arrays.fill(candidateSsim,Double.NaN);java.util.Arrays.fill(realMse,0);java.util.Arrays.fill(realSsim,0);java.util.Arrays.fill(tierMse,0);java.util.Arrays.fill(tierSsim,0);
            tier=0;strictIndex=0;benchmark="";
            strictThermalMin=99;strictThermalMax=-1;strictBatteryMin=9999;strictBatteryMax=-1;strictTemperature();
            for(int c=0;c<4;c++)for(int m=0;m<9;m++){strictVisibility[c][m]=0;java.util.Arrays.fill(strictWall[c][m],Double.NaN);java.util.Arrays.fill(strictGpu[c][m],Double.NaN);}
            strictHeader=String.format(Locale.US,"Geometry calibration v20 | %dx%d | %d objs / %,d tris | %d lights | %d x %d | Stress %s | %s",
                tw,th,objectCount,objectCount*vertexCount/3,lightCount,baseFps,multiplier,strictStress?"ON":"OFF",renderer);
            // Drain commands already submitted by the live scene. No live query is active at callback boundary.
            GLES30.glFinish();pollLive();resetLive();
            blankBenchmarkScreen();GLES30.glFinish();
            owner.report(strictHeader+"\nSTRICT: scene paused; AUTO and live timer polling suspended. 108 trials + real/synthetic quality checks. Calibrate/Bench to stop.");
        }
        float strictAngle(float t){return strictStress?(float)Math.sin(t*5.2f)*.65f:0;}
        void strictFrame(int work,int k){
            float t=2+k/(float)(baseFps*multiplier);
            if(work<5){int m=work+1;step(m,t,strictAngle(t),m==1||m==2||m==5||Math.floorMod(k,multiplier)==0);}
            else if(work==5)step(4,t,strictAngle(t),true);
            else if(work==6){float q=realTime+(1+Math.floorMod(k,multiplier-1))/(float)(baseFps*multiplier);step(4,q,strictAngle(q),false);}
            else if(work==7){int next=1-idx;float jx=(jitterSequence%2==0?.25f:-.25f)*2/lw,jy=(jitterSequence%4<2?.25f:-.25f)*2/lh;jitterSequence++;render(low[next],0,t,strictAngle(t),t,strictAngle(t),null,null,jx,jy,0,0);idx=next;}
            else {int next=1-idx;render(high[next],2,realTime,realYaw,realTime,realYaw,high[idx],lastLow,oldJx,oldJy,0,0);idx=next;}
        }
        void strictWarm(int work){
            history=false;idx=0;phase=0;jitterSequence=0;
            if(work==6||work==8){
                // Establish the same real-history timestamp for every synthetic-only trial.
                for(int k=-24;k<0;k+=multiplier)step(4,2+k/(float)(baseFps*multiplier),strictAngle(2+k/(float)(baseFps*multiplier)),true);
                step(4,2,strictAngle(2),true);
                for(int k=-24;k<0;k++)strictFrame(work,k);
            }else for(int k=-24;k<0;k++)strictFrame(work,k);
            GLES30.glFinish();checkGL("strict warmup");
        }
        void strictChunk(){
            if(cancelBench){finishStrict("Cancelled");return;}
            strictTemperature();
            if(owner.thermal>=3){finishStrict("Stopped: Android thermal status >= 3");return;}
            if(strictQuality){strictQualityChunk();return;}
            int round=StrictPlan.round(strictIndex),work=StrictPlan.work(strictIndex),cfg=StrictPlan.config(strictIndex);
            activeVariant=3;activeGeom=cfg;cpuLights=true;fastGather=false;tier=0;
            if(cfg==3&&!compactAvailable){strictIndex++;if(strictIndex==StrictPlan.TRIALS){strictQuality=true;strictQualityIndex=0;}return;}
            owner.report(strictHeader+"\nSTRICT "+(strictIndex+1)+"/"+StrictPlan.TRIALS+" | round "+(round+1)+"/3 | "+StrictPlan.CONFIG[cfg]+" | "+StrictPlan.WORK[work]+" | scene paused");
            strictWarm(work);submittedSum=possibleSum=visibilityDraws=0;
            int total=StrictPlan.frames(work);double wall=0,gpu=0;boolean valid=timerSupported;
            // One trial in one GL callback. No swap, UI draws, live timers or AUTO inside timed work.
            // A sync batch bounds the 32-bit elapsed query and makes cancellation possible.
            for(int off=0;off<total;off+=6){
                if(cancelBench){finishStrict("Cancelled");return;}
                int count=Math.min(6,total-off);boolean timed=timerSupported;
                GLES30.glFinish();long t0=System.nanoTime();
                if(timed){
                    GLES30.glGetIntegerv(GPU_DISJOINT,disjointValue,0);if(disjointValue[0]!=0)valid=false;
                    GLES30.glBeginQuery(TIME_ELAPSED,queryId);
                    if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){timed=false;timerSupported=false;valid=false;}
                }
                for(int j=0;j<count;j++)strictFrame(work,off+j);
                if(timed)GLES30.glEndQuery(TIME_ELAPSED);
                GLES30.glFinish();double batchMs=(System.nanoTime()-t0)/1e6;wall+=batchMs;
                if(timed){
                    GLES30.glGetQueryObjectuiv(queryId,GLES30.GL_QUERY_RESULT,queryValue,0);
                    GLES30.glGetIntegerv(GPU_DISJOINT,disjointValue,0);
                    long ns=Integer.toUnsignedLong(queryValue[0]);
                    if(GLES30.glGetError()!=GLES30.GL_NO_ERROR||disjointValue[0]!=0||!StrictPlan.validTimer(ns/1e6,batchMs)){valid=false;rejectedTimers++;}
                    else gpu+=ns/1e6;
                }else valid=false;
                checkGL("strict trial");
            }
            strictVisibility[cfg][work]+=(possibleSum==0?1:submittedSum/(double)possibleSum)/3;
            strictWall[cfg][work][round]=wall/total;
            strictGpu[cfg][work][round]=valid?gpu/total:Double.NaN;
            strictIndex++;strictTemperature();
            blankBenchmarkScreen();
            if(strictIndex==StrictPlan.TRIALS){strictQuality=true;strictQualityIndex=0;}
        }
        double psnr(double mse){return 10*Math.log10(65025/Math.max(1e-12,mse));}
        void strictQualitySample(int variant,int qualityTier,int position,int sceneSample){
            activeVariant=3;activeGeom=variant;cpuLights=true;fastGather=false;tier=qualityTier;
            history=false;idx=0;jitterSequence=0;float t=1+sceneSample*.37f;
            for(int j=0;j<8;j++){float q=t+j/(float)baseFps;step(4,q,strictAngle(q),true);}
            float rt=t+7/(float)baseFps;int saveReal=activeVariant,saveGeometry=activeGeom;activeVariant=0;activeGeom=0;render(nativeT,0,rt,strictAngle(rt),rt,strictAngle(rt),null,null,0,0,0,0);activeVariant=saveReal;activeGeom=saveGeometry;
            GLES30.glFinish();ByteBuffer realRef=read(nativeT);qualityMse[2]=qualitySsim[2]=0;quality(nativeT,realRef,high[idx],2);sampleRealMse=qualityMse[2];sampleRealSsim=qualitySsim[2];
            float q=rt+(position+1f)/(baseFps*multiplier);step(4,q,strictAngle(q),false);
            int save=activeVariant;activeVariant=0;activeGeom=0;render(nativeT,0,q,strictAngle(q),q,strictAngle(q),null,null,0,0,0,0);activeVariant=save;activeGeom=saveGeometry;
            GLES30.glFinish();ByteBuffer ref=read(nativeT);
            qualityMse[2]=qualitySsim[2]=0;quality(nativeT,ref,currentFG,2);
        }
        void strictQualityChunk(){
            int samples=2*(multiplier-1);
            if(strictQualityIndex<4*samples){
                int c=strictQualityIndex/samples,p=strictQualityIndex%samples;
                owner.report(strictHeader+"\nQuality gate "+GEO[c]+" "+(p+1)+"/"+samples);
                if(c==3&&!compactAvailable){strictQualityIndex++;if(strictQualityIndex==4*samples){strictWinner=0;for(int j=1;j<3;j++)if(StrictPlan.eligible(candidateMse[0],candidateSsim[0],candidateMse[j],candidateSsim[j])&&StrictPlan.eligible(realMse[0],realSsim[0],realMse[j],realSsim[j])&&StrictPlan.better(strictWall[strictWinner][3],strictWall[j][3]))strictWinner=j;}return;}
                strictQualitySample(c,0,p%(multiplier-1),p/(multiplier-1));
                if(p==0){candidateMse[c]=candidateSsim[c]=0;}
                candidateMse[c]+=qualityMse[2]/samples;candidateSsim[c]+=qualitySsim[2]/samples;realMse[c]+=sampleRealMse/samples;realSsim[c]+=sampleRealSsim/samples;
                strictQualityIndex++;
                if(strictQualityIndex==4*samples){
                    strictWinner=0;
                    for(int j=1;j<4;j++)if((j!=3||compactAvailable)&&StrictPlan.eligible(candidateMse[0],candidateSsim[0],candidateMse[j],candidateSsim[j])&&StrictPlan.eligible(realMse[0],realSsim[0],realMse[j],realSsim[j])&&StrictPlan.better(strictWall[strictWinner][3],strictWall[j][3]))strictWinner=j;
                }
            }else{
                int p=strictQualityIndex-4*samples,qt=p/samples,k=p%samples;
                owner.report(strictHeader+"\nAdaptive quality "+(qt+1)+"/4 sample "+(k+1)+"/"+samples);
                strictQualitySample(strictWinner,qt,k%(multiplier-1),k/(multiplier-1));
                tierMse[qt]+=qualityMse[2]/samples;tierSsim[qt]+=qualitySsim[2]/samples;strictQualityIndex++;
                if(strictQualityIndex==8*samples){finishStrict("Complete");return;}
            }
            blankBenchmarkScreen();
        }
        String rangeTemp(int lo,int hi,boolean battery){if(hi<0)return "n/a";return battery?String.format(Locale.US,"%.1f..%.1f C",lo/10f,hi/10f):lo+".."+hi;}
        void finishStrict(String reason){
            GLES30.glFinish();blankBenchmarkScreen();
            cpuLights=strictCpuSaved;fastGather=strictGatherSaved;tier=savedTier;activeVariant=savedVariant;activeGeom=savedGeom;
            strictRunning=false;benchmarkRunning=false;cancelBench=false;benchRequested=false;strictRequested=false;
            history=false;lastMode=-1;phase=0;nextDue=lastEmit=lastTick=0;clock.reset();resetLive();
            intervalN=intervalPos=0;frames=reals=callbacks=late=shortFrames=0;reportStart=System.nanoTime();
            StringBuilder out=new StringBuilder(strictHeader);
            out.append("\n").append(reason).append(" | ").append(strictIndex).append("/").append(StrictPlan.TRIALS).append(" trials | thermal ").append(rangeTemp(strictThermalMin,strictThermalMax,false)).append(" | battery ").append(rangeTemp(strictBatteryMin,strictBatteryMax,true));
            out.append("\nWall median FPS [min..max], GPU median ms; phases wall/GPU ms. 60 frames/mode, 24/phase, 3 rounds.\nRejected GPU batches: ").append(rejectedTimers);
            double best=Double.POSITIVE_INFINITY;int bestCfg=-1;
            for(int c=0;c<4;c++){
                out.append("\n\n").append(StrictPlan.CONFIG[c]);
                for(int m=0;m<9;m++){
                    double[] v=strictWall[c][m],g=strictGpu[c][m];double med=StrictPlan.median(v),gm=StrictPlan.median(g);
                    out.append("\n").append(StrictPlan.WORK[m]).append(": ");
                    if(!Double.isFinite(med)){out.append(c==3&&!compactAvailable?"skipped: GPU centers unavailable":"incomplete");continue;}
                    if(m<5)out.append(String.format(Locale.US,"%.2f FPS [%.2f..%.2f]",1000/med,1000/StrictPlan.max(v),1000/StrictPlan.min(v)));
                    else out.append(String.format(Locale.US,"%.2f ms [%.2f..%.2f]",med,StrictPlan.min(v),StrictPlan.max(v)));
                    out.append(Double.isFinite(gm)?String.format(Locale.US," | GPU %.2f ms",gm):" | GPU n/a");
                    out.append(String.format(Locale.US," | submitted %.1f%% | raw wall ms %.3f, %.3f, %.3f",strictVisibility[c][m]*100,v[0],v[1],v[2]));
                    if(Double.isFinite(gm))out.append(String.format(Locale.US," | raw GPU ms %.3f, %.3f, %.3f",g[0],g[1],g[2]));
                    if(m==3&&med<best){best=med;bestCfg=c;}
                }
            }
            if(reason.equals("Complete")&&strictIndex==StrictPlan.TRIALS){
                out.append("\n\nFastest raw SR+FG: ").append(StrictPlan.CONFIG[bestCfg]).append(String.format(Locale.US," %.2f FPS",1000/best));
                out.append("\nQuality gate (same legacy native reference):");
                for(int c=0;c<4;c++){if(c==3&&!compactAvailable){out.append("\nCompact quality skipped");continue;}out.append(String.format(Locale.US,"\n%s FG %.2f dB / %.4f | SR real %.2f dB / %.4f",GEO[c],psnr(candidateMse[c]),candidateSsim[c],psnr(realMse[c]),realSsim[c]));}
                out.append("\nSelected: ").append(GEO[strictWinner]).append(" (>=2% improvement, non-overlap and quality gate).");
                for(int q=0;q<4;q++)out.append(String.format(Locale.US,"\nTier %d quality %.2f dB / %.4f",q,psnr(tierMse[q]),tierSsim[q]));
                boolean trust=true;for(int m=0;m<9;m++)trust&=Double.isFinite(StrictPlan.median(strictGpu[strictWinner][m]));
                // Profile uses the frozen settings and stress flag, not a setting changed while the test was running.
                String key="v19:"+renderer+":"+driverVersion+":"+tw+"x"+th+":"+objectCount+":"+meshDetail+":"+lightCount+":"+baseFps+":"+multiplier+":"+strictStress;
                owner.getSharedPreferences("gpu_calibration_v19",0).edit().putInt(key,3).putInt(key+":geo",strictWinner).putBoolean(key+":timer",trust).apply();
                calibrationKey="";appliedShader=-1;
                out.append("\nProfile saved. Shader Auto applies it at next real boundary. GPU timer ").append(trust?"passed":"untrusted; cadence fallback");
            }
            out.append("\nSpec CPU is fixed across geometry trials. Raw is baseline, indexed retains original winding, backface fixes winding, compact adds conservative frustum rejection. GPU center readback: "+(compactAvailable?"OK":"unavailable; compact skipped")+". Strict excludes swap/display and quality readback. Tier 0/1/2/3 FG 100/87.5/75/75%, LR 100/100/100/75%.");
            benchmark=out.toString();owner.report(benchmark);
        }
        static double percentile(double[] a,int n,double q){if(n==0)return 0;double[] v=java.util.Arrays.copyOf(a,n);java.util.Arrays.sort(v);return v[Math.max(0,(int)Math.ceil(n*q)-1)];}
        public void onDrawFrame(GL10 g){
            if(failed||nativeT==null){if(suiteRequested){suiteRequested=false;finalReport="MobFGSR AutoSuite v28 | Renderer unavailable";owner.suiteFinished(finalReport,false);}return;}
            try{
                if(suiteTick(System.nanoTime()))return;
                if(benchmarkRunning){if(strictRunning)strictChunk();else benchChunk();return;}
                applySettings();if(dual==null)pollLive();if(phase==0||!history||strictRequested||benchRequested)applyPerf();
                if(strictRequested){beginStrict();return;}
                if(benchRequested){benchRequested=false;beginBench();benchChunk();return;}
                long n=System.nanoTime();double callbackDt=lastTick==0?0:(n-lastTick)/1e6;lastTick=n;callbacks++;
                int m=mode;if(m!=lastMode){stopDual();resetQueue();history=false;phase=0;over=under=0;lastMode=m;nextDue=lastEmit=0;clock.reset();resetLive();policy.switched(n);intervalN=intervalPos=0;transN=transPos=0;frames=reals=callbacks=late=shortFrames=0;reportStart=n;}
                if(rateQuality){rateQualityChunk(n);return;}
                boolean launch=suiteLaunch,wasSuite=suite!=null;suiteLaunch=false;updatePipeTest(n);if(launch&&suite!=null&&!pipeTesting&&!suiteCooling){finishSuite("Stopped: "+pipelineReport);return;}if(wasSuite&&(suite==null||suiteCooling)){blankBenchmarkScreen();return;}if(rateQuality){blankBenchmarkScreen();return;}n=System.nanoTime();
                int requested=pipeTesting?(rateTesting?(testStage==3?4:testStage==4?6:3):soakTesting?5:testStage==0?0:testStage+2):wantPipe==0?5:wantPipe==1?0:wantPipe<=3?wantPipe+1:wantPipe-3;
                int selectedPipe=m==4?(requested>=3?(dualUnavailable||(automatic&&requested!=5)||activeVariant!=3||!instancing?0:requested):(pipeUnavailable?0:requested)):0;
                switchPipe(selectedPipe,n);if(activePipe<3)owner.setVsyncDriven(false);
                long period=(long)(1e9/outputRate());
                if(activePipe>0){
                    try{if(activePipe>=3)dualFrame(n,period);else bufferedFrame(n,period);}
                    catch(Exception ex){
                        if(liveActive>=0)endLive();
                        pipeError=(activePipe>=3?"Dual":"Queue")+" fallback: "+ex.getMessage();if(activePipe>=3)dualUnavailable=true;else pipeUnavailable=true;
                        if(pipeTesting)finishPipeTest(pipeError);
                        stopDual();freeSnapshots();for(int j=0;j<16&&GLES30.glGetError()!=GLES30.GL_NO_ERROR;j++){}
                        switchPipe(0,n);drawViews(4,true);
                    }
                }else{
                boolean emit=newPace?(appliedPace==1?clock.dueEven(n,period,(long)(.45e9/Math.max(30,frameRefresh()))):clock.due(n,period,(long)(.45e9/Math.max(30,frameRefresh())))):nextDue==0||n+1000000L>=nextDue;
                if(emit){
                    double dt=lastEmit==0?0:(n-lastEmit)/1e6;lastEmit=n;
                    if(!newPace){if(nextDue==0||n-nextDue>period)nextDue=n+period;else nextDue+=period;}
                    boolean real=m==1||m==2||m==5||phase==0||!history;
                    if(dt>0&&dt<500)cadence=cadence==0?dt:cadence*.85+dt*.15;
                    if(real)adjust(n,dt,true,m);
                    float t=(n-(pipeTesting?testStageStart:start))*1e-9f;float a=frameYaw()+(stress?(float)Math.sin(t*5.2)*.65f:0);
                    beginLive(real);step(m,t,a,real);lastReal=real;phase=(phase+1)%multiplier;frames++;recordProduced(real);recordPresent(n,period,0);
                    if(dt>0&&dt<1000){intervals[intervalPos++%intervals.length]=dt;intervalN=Math.min(intervalN+1,intervals.length);if(dt>period/1e6*1.5)late++;if(dt<period/1e6*.75)shortFrames++;
                        if(n-lastSwitch<1000000000L){transitionIntervals[transPos++%transitionIntervals.length]=dt;transN=Math.min(transN+1,transitionIntervals.length);}}
                }
                drawViews(m,lastReal);endLive();
                }
                presentProbe.beforeSwap(contentSerial,System.nanoTime());
                if(n-reportStart>=1000000000L){double seconds=(n-reportStart)*1e-9;
                    String thermal=owner.thermal<0?"n/a":Integer.toString(owner.thermal);
                    String temp=owner.batteryTemp<0?"n/a":String.format(Locale.US,"%.1f C",owner.batteryTemp/10f);
                    String s=String.format(Locale.US,"%s | new %.1f/s | real %.1f/s | callbacks %.1f/s | P99 %.1f ms | late %d | HR %.1f%% | switches %d | switch P99 %.1f ms",NAMES[m],frames/seconds,(m==1?frames:reals)/seconds,callbacks/seconds,pipeLive.pInterval(.99),late,(dual==null?tier:dual.tier)==0?100.0:(dual==null?tier:dual.tier)==1?87.5:75.0,dual==null?changes:dual.tierChanges,percentile(transitionIntervals,transN,.99));
                    s+=String.format(Locale.US," | LR %d%% | %s | %s",(dual==null?tier:dual.tier)>=3?75:100,VARIANT[activeVariant],gpuDescription().substring(3));
                    s+=String.format(Locale.US,"\n%d×%d | %d objs / %,d tris | %d lights | %d×%d FPS (cap %.0f) | thermal %s / battery %s | %s",tw,th,objectCount,objectCount*vertexCount/3,lightCount,baseFps,frameMultiplier(),outputRate(),thermal,temp,instancing?"VBO":"fallback");
                    s+=String.format(Locale.US," | Geo %s | last %d/%d instances",GEO[activeGeom],lastVisible,objectCount);
                    s+=String.format(Locale.US," | Pace %s | P50 %.1f ms (last 5s) | short %d",appliedPace==1?"even":appliedPace==2?"v14":"v15",pipeLive.pInterval(.50),shortFrames);
                    s+="\nLive intervals last 5s; counts last report window\nPipe "+(activePipe==0?"direct":activePipe==5?"production":activePipe==6?"predictive":activePipe>=3?"dual "+(activePipe-2):"old "+activePipe)+" | queued "+(activePipe>=3?dualPending:queue.count)+" | "+pipeLive.report(seconds,activePipe>0);
                    if(dual!=null)s+="\nDual depth "+dual.depth+" | effective "+dual.effectiveDepth+" | tier "+dual.tier+" | FG actual x"+dual.activeMult+" | requested x"+dual.requestedMult+" | depth/tier/mult switches "+dual.depthChanges+"/"+dual.tierChanges+"/"+dual.multChanges+" | predicted load "+(Double.isFinite(dual.predictedLoad)?String.format(Locale.US,"%.1f%%",dual.predictedLoad*100):"n/a")+" | "+vsyncLive.report();
                    s+="\nSync "+(wantGrid?"grid":"v22")+" | "+presentProbe.report();
                    if(dual!=null){s+="\n"+dual.memoryReport()+"\nLast report window: "+dual.diagnosticReport(liveDiagnostics);liveDiagnostics=dual.diagnostics();}
                    if(pipeTesting)s+="\n"+(rateTesting?"Rate "+(30*frameMultiplier())+" FPS "+(testStage+1)+"/5":loadTesting?"Load stage "+(loadStage+1)+"/3":enduranceTesting?"Endurance 180s":soakTesting?"Stability":"Pipe A/B stage "+(testStage+1)+"/3")+" "+(measuring?"measuring":"warming")+" "+String.format(Locale.US,"%.1f s",(n-(measuring?testMeasureStart:testStageStart))*1e-9);
                    if(!pipeError.isEmpty())s+="\n"+pipeError;if(!pipelineReport.isEmpty())s+="\n"+pipelineReport;
                    if(m==0)s+=" | TL Native TR Low BL FG BR SR+FG";if(m==6)s+=" | error ×5";
                    if(!benchmark.isEmpty())s+="\n"+benchmark;
                    owner.report(s);testBanner(n);frames=reals=callbacks=late=shortFrames=0;pipeLive.generated=pipeLive.real=pipeLive.shown=pipeLive.repeat=pipeLive.missed=pipeLive.late=pipeLive.shortCount=0;vsyncLive.shown=vsyncLive.starved=vsyncLive.skipped=0;reportStart=n;
                }
            }catch(Exception e){if(suite!=null){if(pipeTesting)finishPipeTest("Rendering error: "+e.getMessage());else finishSuite("Rendering error: "+e.getMessage());}stopDual();failed=true;benchmarkRunning=false;strictRunning=false;owner.report("Rendering error: "+e.getMessage());}
        }

        static final String ERROR_BLIT="""
        #version 300 es
        precision highp float;in vec2 uv;uniform sampler2D referenceImage,image;out vec4 outColor;
        void main(){vec3 a=texture(referenceImage,uv).rgb,b=texture(image,uv).rgb;float e=clamp(length(a-b)*5./1.732,0.,1.);outColor=vec4(e,e*e,0.,1.);}
        """;
        static final String QUAD="""
        #version 300 es
        layout(location=0) in vec2 pos;out vec2 uv;
        void main(){uv=pos*.5+.5;gl_Position=vec4(pos,0,1);}
        """;
        static final String BLIT="""
        #version 300 es
        precision highp float;in vec2 uv;uniform sampler2D image;uniform vec2 crop;out vec4 outColor;
        void main(){vec2 halfTex=.5/vec2(textureSize(image,0));outColor=texture(image,clamp(uv*crop,halfTex,crop-halfTex));}
        """;
        static final String VS="""
        #version 300 es
        precision highp float;precision highp int;
        uniform mat4 vp,oldVP;uniform float t,oldT;uniform vec2 jitter,oldJitter;
        out vec3 world,normal,localP;out vec4 oldClip;flat out int oid;
        layout(location=0) in vec3 meshPos;layout(location=1) in vec3 meshNormal;layout(location=2) in float instanceId;
        uniform int useUniformId,drawId,kind,valid;
        float hash(float x){return fract(sin(x*91.713)*4375.13);}
        mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
        void transform(int id,float time,vec3 p,vec3 n,out vec3 q,out vec3 nn){
            vec3 pos=vec3(0),s=vec3(1);float r=0.;
            if(id==0){pos=vec3(0,-.25,0);s=vec3(14,.25,14);}
            else if(id<65){int k=id-1;float x=float(k%8)-3.5,z=float(k/8)-3.5;float hh=.45+hash(float(id))*1.8;
              pos=vec3(x*2.8,hh,z*2.8);s=vec3(.75,hh,.75);}
            else if(id<113){int k=id-65;float x=float(k%12)-5.5;float z=k<24?-6.8:6.8;
              pos=vec3(x*1.35,k%2==0?.65:1.35,z+float(k/12%2)*.35);s=k%2==0?vec3(.07,.65,.07):vec3(.62,.045,.045);}
            else if(id<129){float k=float(id-113);float a=time*(.55+hash(k)*.65)+k*.63;
              pos=vec3(sin(a)*(4.+hash(k)*4.),2.4+sin(a*1.8+k)*.8,cos(a)*(4.+hash(k)*4.));s=vec3(.52,.22,.4);r=a;}
            else if(id<144){float k=float(id-129);float a=time*1.25+k*.48;pos=vec3(sin(a)*9.,.45,cos(a)*9.);s=vec3(.5,.4,.8);r=-a;}
            else {float k=float(id-144);float x=hash(k+17.)*26.-13.,z=hash(k+31.)*26.-13.;float h=.06+hash(k+12.)*.18;pos=vec3(x,h+hash(k+8.)*3.,z);s=vec3(.06+hash(k+7.)*.10,h,.06+hash(k+3.)*.12);if(id%7==0){pos.x+=sin(time+k)*.5;r=time*.7+k;}}
            q=p*s;q.xz=rot(r)*q.xz;q+=pos;nn=n;nn.xz=rot(r)*nn.xz;
        }
        void main(){int id=useUniformId!=0?drawId:int(instanceId+.5);vec3 p=meshPos,n=meshNormal,old,unused;
            transform(id,t,p,n,world,normal);old=world;if(kind!=0&&valid!=0)transform(id,oldT,p,n,old,unused);localP=p;oid=id+1;
            gl_Position=vp*vec4(world,1);gl_Position.xy+=jitter*gl_Position.w;oldClip=oldVP*vec4(old,1);oldClip.xy+=oldJitter*oldClip.w;}
        """;
        static final String FS="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int kind,valid,lightCount,cpuLights,fastGather;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);if(fastGather!=0&&abs(id-float(oid))>=.5)return false;float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
            return abs(id-float(oid))<.5&&abs(z-want)<max(.12,want*.015);
        }
        bool gather(highp sampler2D col,highp sampler2D dep,highp sampler2D ids,vec2 uv,float d,out vec3 c){
            c=vec3(0);if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            vec2 p=uv*vec2(textureSize(dep,0))-.5;ivec2 ip=ivec2(floor(p));vec2 q=fract(p);float total=0.;
            if(fastGather!=0){
                bool a=match(dep,ids,ip,d),b=match(dep,ids,ip+ivec2(1,0),d),e=match(dep,ids,ip+ivec2(0,1),d),g=match(dep,ids,ip+ivec2(1,1),d);
                if(a&&b&&e&&g){c=texture(col,uv).rgb;return true;}
                vec4 w=vec4((1.-q.x)*(1.-q.y),q.x*(1.-q.y),(1.-q.x)*q.y,q.x*q.y);
                if(a){c+=texelFetch(col,ip,0).rgb*w.x;total+=w.x;}if(b){c+=texelFetch(col,ip+ivec2(1,0),0).rgb*w.y;total+=w.y;}
                if(e){c+=texelFetch(col,ip+ivec2(0,1),0).rgb*w.z;total+=w.z;}if(g){c+=texelFetch(col,ip+ivec2(1,1),0).rgb*w.w;total+=w.w;}
            }else for(int y=0;y<2;y++)for(int x=0;x<2;x++){ivec2 s=ip+ivec2(x,y);float w=(x==0?1.-q.x:q.x)*(y==0?1.-q.y:q.y);
              if(match(dep,ids,s,d)){c+=texelFetch(col,s,0).rgb*w;total+=w;}}
            if(total<.25)return false;c/=total;return true;
        }
        vec3 shade(bool full){
            vec3 n=normalize(normal);float k=float(oid);vec3 base=.35+.29*sin(vec3(.73,1.31,2.09)*k+vec3(0,2,4));
            if(oid==1)base=mix(vec3(.12,.17,.21),vec3(.22,.27,.31),mod(floor(world.x)+floor(world.z),2.));
            vec3 p=oid==1?world:localP;vec3 a=abs(n);vec2 q=a.y>.5?p.xz:(a.x>.5?p.zy:p.xy);
            float grid=max(step(.92,fract(q.x*8.)),step(.92,fract(q.y*8.)));
            base*=1.-.34*grid;
            float l=.32+.55*max(dot(n,normalize(vec3(.6,.85,.4))),0.);
            vec3 result=base*l;
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=cpuLights!=0?lightPos[j].xyz:vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);vec3 lc=cpuLights!=0?lightColor[j].xyz:(.09+.04*sin(s+vec3(0,2,4)));result+=base*lc*w;}
            return clamp(result,0.,1.);
        }
        void main(){
            idOut=vec4(float(oid%256)/255.,float(oid/256)/255.,0,1);
            if(kind==0){color=vec4(shade(true),1);return;}
            vec3 old=vec3(0);bool ok=false;
            if(valid==1&&oldClip.w>0.){vec3 ndc=oldClip.xyz/oldClip.w;ok=gather(histColor,histDepth,histId,ndc.xy*.5+.5,ndc.z*.5+.5,old);}
            if(kind==1){color=vec4(ok?old:shade(false),1);return;}
            vec2 uv=gl_FragCoord.xy/size+lrJitter*.5;vec3 cur;
            bool lrOK=gather(lrColor,lrDepth,lrId,uv,gl_FragCoord.z,cur);
            if(!lrOK)cur=shade(false);
            if(ok&&lrOK){vec3 lo=cur,hi=cur;ivec2 s=ivec2(uv*vec2(textureSize(lrColor,0)));
               for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){ivec2 p=s+ivec2(x,y);if(match(lrDepth,lrId,p,gl_FragCoord.z)){vec3 q=texelFetch(lrColor,p,0).rgb;lo=min(lo,q);hi=max(hi,q);}}
               cur=mix(cur,clamp(old,lo,hi),.72);}
            color=vec4(cur,1);
        }
        """;
    }
}

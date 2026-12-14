package dev.mobfgsr.mobile;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;

/** Separate producer context: FBOs/VAOs local, textures and fences shared. */
final class DualPipeline {
    private final MainActivity.Lab parent;
    private final EGLDisplay display;
    private final EGLContext share;
    private final EGLConfig config;
    private final int width,height,objects,detail,lights,mult,geometry;
    private final boolean adaptive,resolution,dynamicSR,predictive,sharedMetadata,cacheEnabled,validate;
    volatile ImageValidation validation;
    volatile long cacheBuilds,cacheHits;
    private final ProductionDepth production;
    private final MetadataPair metadataPair=new MetadataPair();
    private final int[] metaId=new int[2],metaDepth=new int[2];
    private final FrameReserve reserve=new FrameReserve();
    volatile int effectiveDepth=1;
    private long queueWaitNs,slotWaitNs,queueWaitCount,slotWaitCount,emptyMiss,fenceMiss,realFenceMiss,fgFenceMiss;
    private final boolean[] realSlot=new boolean[4];
    private final int[] reserveFrames=new int[2];
    private final PredictivePolicy policy;
    private final boolean adaptiveMult;
    volatile int activeMult,requestedMult,multChanges,gpuMeasuredTier=-1;
    volatile double predictedLoad=Double.NaN;
    private final int[] multFrames=new int[3];
    volatile int depth=1,tier=0,depthChanges=0,tierChanges=0;
    private int windowStarved,windowSkipped;private long windowStart;
    private final int[] cropW=new int[4],cropH=new int[4];
    private final int[] tierFrames=new int[4],depthFrames=new int[2];
    final long createdNanos=System.nanoTime();
    private final boolean stress,timer,compact,gridSync;private volatile boolean frozen;
    private final long displayPeriod;
    private final PhaseGrid grid=new PhaseGrid();
    volatile int loadRepeat=1;
    private final float fixedYaw;
    private final long period;
    private final float[] centers;
    private final Object lock=new Object();
    private final SharedSlots slots=new SharedSlots();
    private final long[] readyFence=new long[4],releaseFence=new long[4],stamp=new long[4];
    private final int[] textures=new int[4];
    private final FramePipeline.PresentClock clock=new FramePipeline.PresentClock();
    private final Thread worker;
    private volatile boolean stop=false;
    volatile boolean initialized=false;
    volatile String error="";
    volatile double gpuReal=0,gpuFG=0;
    volatile int gpuRealSamples=0,gpuFGSamples=0;
    private int generated,realGenerated;
    private boolean started=false;
    private long lastVsync=0;
    static final class Tick {
        int texture,generated,real,missed,pending,cropW,cropH;boolean shown,repeat;long stamp,vsync;
    }
    DualPipeline(MainActivity.Lab p,int queueDepth,long period){
        parent=p;adaptive=queueDepth==3;predictive=queueDepth==4;production=new ProductionDepth(period);sharedMetadata=p.wantSharedMeta;cacheEnabled=p.wantTransformCache&&p.activeGeom==2;validate=p.wantValidation;depth=adaptive?production.depth:predictive?1:queueDepth;effectiveDepth=depth;resolution=adaptive&&p.automatic;dynamicSR=p.dynamicSR;this.period=period;width=p.tw;height=p.th;objects=p.objectCount;detail=p.meshDetail;lights=p.lightCount;mult=p.frameMultiplier();policy=new PredictivePolicy(mult);policy.externalDepth=adaptive;activeMult=requestedMult=mult;adaptiveMult=adaptive&&p.wantAdaptiveFG&&!p.rateTesting;geometry=p.activeGeom;stress=p.stress;fixedYaw=p.frameYaw();frozen=p.pipeTesting;gridSync=p.wantGrid;displayPeriod=(long)(1e9/Math.max(30,p.frameRefresh()));timer=p.appliedLiveTimer;compact=p.compactAvailable;centers=p.centers.clone();
        display=EGL14.eglGetCurrentDisplay();share=EGL14.eglGetCurrentContext();
        if(display==EGL14.EGL_NO_DISPLAY||share==EGL14.EGL_NO_CONTEXT)throw new IllegalStateException("no EGL context");
        int[] id=new int[1];if(!EGL14.eglQueryContext(display,share,EGL14.EGL_CONFIG_ID,id,0))throw new IllegalStateException("EGL config query");
        EGLConfig[] choices=new EGLConfig[1];int[] count=new int[1];
        if(!EGL14.eglChooseConfig(display,new int[]{EGL14.EGL_CONFIG_ID,id[0],EGL14.EGL_NONE},0,choices,0,1,count,0)||count[0]<1)throw new IllegalStateException("EGL share config");
        int[] flags=new int[1];EGL14.eglGetConfigAttrib(display,choices[0],EGL14.EGL_SURFACE_TYPE,flags,0);
        if((flags[0]&EGL14.EGL_PBUFFER_BIT)==0){
            int[] attrs={EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_NONE};
            if(!EGL14.eglChooseConfig(display,attrs,0,choices,0,1,count,0)||count[0]<1)throw new IllegalStateException("no ES3 pbuffer config");
        }
        config=choices[0];worker=new Thread(this::produce,"MobFGSR-EGL-producer");worker.start();
    }
    static boolean signaled(long fence){
        if(fence==0)return false;
        int status=GLES30.glClientWaitSync(fence,0,0);
        if(status==GLES30.GL_WAIT_FAILED)throw new IllegalStateException("shared fence wait");
        return status==GLES30.GL_ALREADY_SIGNALED||status==GLES30.GL_CONDITION_SATISFIED;
    }
    private void produce(){
        EGLContext ctx=EGL14.EGL_NO_CONTEXT;EGLSurface surf=EGL14.EGL_NO_SURFACE;MainActivity.Lab r=null;
        MainActivity.Lab.Target[] targets=new MainActivity.Lab.Target[4];boolean current=false;
        try{
            ctx=EGL14.eglCreateContext(display,config,share,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);
            if(ctx==EGL14.EGL_NO_CONTEXT)throw new IllegalStateException("shared context 0x"+Integer.toHexString(EGL14.eglGetError()));
            surf=EGL14.eglCreatePbufferSurface(display,config,new int[]{EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE},0);
            if(surf==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(display,surf,surf,ctx))throw new IllegalStateException("pbuffer current 0x"+Integer.toHexString(EGL14.eglGetError()));
            current=true;r=new MainActivity.Lab(parent.owner);r.tw=width;r.th=height;r.lw=width/2;r.lh=height/2;r.objectCount=objects;r.meshDetail=detail;r.lightCount=lights;r.multiplier=mult;r.activeVariant=3;r.activeGeom=geometry;r.instancing=true;
            for(int k=0;k<3;k++)r.specCPU[k]=MainActivity.Lab.program(ShaderBank.VS[k],ShaderBank.CPU[k]);
            r.scene=r.specCPU[0];int[] name=new int[1];GLES30.glGenVertexArrays(1,name,0);r.vao=name[0];r.setupMesh();r.setupIndexed();r.changeMesh(detail);
            r.compactAvailable=compact;System.arraycopy(centers,0,r.centers,0,centers.length);
            for(int i=0;i<4;i++){targets[i]=new MainActivity.Lab.Target(width,height,!sharedMetadata);textures[i]=targets[i].c;}
            if(sharedMetadata){
                for(int j=0;j<2;j++){metaId[j]=targets[0].tex(GLES30.GL_RG8,GLES30.GL_RG,GLES30.GL_UNSIGNED_BYTE,false);metaDepth[j]=targets[0].tex(GLES30.GL_DEPTH_COMPONENT24,GLES30.GL_DEPTH_COMPONENT,GLES30.GL_UNSIGNED_INT,false);}
                for(MainActivity.Lab.Target t:targets){t.attachMetadata(metaId[1],metaDepth[1]);t.attachMetadata(metaId[0],metaDepth[0]);}
            }
            r.low[0]=new MainActivity.Lab.Target(r.lw,r.lh); // LR is not temporal history
            if(resolution&&dynamicSR)r.lowReduced[0]=new MainActivity.Lab.Target(Math.max(1,r.lw*3/4),Math.max(1,r.lh*3/4));
            if(cacheEnabled)r.transformCache=new TransformCache(objects);
            if(validate){validation=validateImages(r,targets);metadataPair.reset();if(r.transformCache!=null)r.transformCache.reset();}
            r.probeTimer();r.liveTrusted=timer;r.appliedLiveTimer=timer;r.checkGL("dual init");GLES30.glFinish();
            initialized=true;int history=-1,phase=0,sequence=0,cycleTier=0,cycleMult=mult,cycleRepeat=1;float lastT=0,lastAngle=0;
            long origin=System.nanoTime(),next=origin;
            while(!stop){
                r.pollLive();gpuReal=r.realGpu;gpuFG=r.fgGpu;gpuRealSamples=r.realSamples;gpuFGSamples=r.fgSamples;gpuMeasuredTier=r.realSamples>=4&&r.fgSamples>=4?cycleTier:-1;
                int i;
                synchronized(lock){
                    for(int j=0;j<4;j++)if(slots.state[j]==SharedSlots.RELEASE&&signaled(releaseFence[j])){GLES30.glDeleteSync(releaseFence[j]);releaseFence[j]=0;slots.reclaim(j);}
                    reserve.sample(gpuRealSamples>=4?gpuReal:Double.NaN,gpuFGSamples>=4?gpuFG:Double.NaN);
                    if(predictive){
                        effectiveDepth=reserve.limit(System.nanoTime(),depth,phase,cycleMult,period/1e6);
                    }else effectiveDepth=depth;
                    i=slots.acquire(history,effectiveDepth);
                    if(i<0){
                        boolean full=slots.count>=effectiveDepth;
                        long waitStart=System.nanoTime();
                        try{lock.wait(full?25:1);}catch(InterruptedException e){if(stop)break;}
                        long waited=System.nanoTime()-waitStart;
                        if(full){queueWaitNs+=waited;queueWaitCount++;}else{slotWaitNs+=waited;slotWaitCount++;}
                        continue;
                    }
                }
                long n=System.nanoTime();boolean real=phase==0||history<0;
                if(real){
                    int nextTier=tier,nextMult=requestedMult,nextRepeat=loadRepeat;
                    if(nextTier!=cycleTier||nextMult!=cycleMult||nextRepeat!=cycleRepeat){gpuMeasuredTier=-1;r.resetLive();gpuRealSamples=gpuFGSamples=0;}
                    cycleTier=nextTier;cycleMult=nextMult;cycleRepeat=nextRepeat;activeMult=cycleMult;
                }
                int vw=width,vh=height;
                if(real&&next<n-2*period)next=n;
                float t=(next-origin)*1e-9f;next+=period;float a=(frozen?fixedYaw:parent.yaw)+(stress?(float)Math.sin(t*5.2)*.65f:0);
                int meta=metadataPair.destination();
                if(sharedMetadata&&(targets[i].id!=metaId[meta]||targets[i].d!=metaDepth[meta]))targets[i].attachMetadata(metaId[meta],metaDepth[meta]);
                r.beginLive(real);
                if(real){
                    MainActivity.Lab.Target low=cycleTier>=3&&r.lowReduced[0]!=null?r.lowReduced[0]:r.low[0];float jx=(sequence%2==0?.25f:-.25f)*2/low.w,jy=(sequence%4<2?.25f:-.25f)*2/low.h;sequence++;
                    int repeat=cycleRepeat;for(int pass=0;pass<repeat;pass++){
                        r.render(low,0,t,a,t,a,null,null,jx,jy,0,0);
                        r.render(targets[i],2,t,a,lastT,lastAngle,history<0?null:targets[history],low,jx,jy,0,0);
                    }
                    history=i;lastT=t;lastAngle=a;if(sharedMetadata)metadataPair.commitReal(meta);
                }else{
                    vw=cycleTier==0?width:cycleTier==1?width*7/8:width*3/4;
                    vh=cycleTier==0?height:cycleTier==1?height*7/8:height*3/4;
                    MainActivity.Lab.Target dst=targets[i];
                    // Lower-resolution FG viewport; ID/depth never used as history.
                    dst.w=vw;dst.h=vh;
                    try{int repeat=cycleRepeat;for(int pass=0;pass<repeat;pass++)r.render(dst,1,t,a,lastT,lastAngle,targets[history],null,0,0,0,0);}
                    finally{dst.w=width;dst.h=height;}
                }
                r.endLive();if(r.transformCache!=null){cacheBuilds=r.transformCache.builds;cacheHits=r.transformCache.hits;}long fence=GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE,0);if(fence==0)throw new IllegalStateException("producer fence");
                GLES30.glFlush();
                synchronized(lock){readyFence[i]=fence;stamp[i]=n;cropW[i]=vw;cropH[i]=vh;realSlot[i]=real;reserve.submitted(real,(System.nanoTime()-n)/1e6);slots.publish(i);generated++;tierFrames[cycleTier]++;depthFrames[depth-1]++;reserveFrames[effectiveDepth-1]++;multFrames[cycleMult-2]++;if(real)realGenerated++;lock.notifyAll();}
                r.checkGL("dual frame");phase=(phase+1)%cycleMult;
            }
        }catch(Exception e){error=e.toString();synchronized(lock){while(!stop){try{lock.wait(50);}catch(InterruptedException interrupted){break;}}}}
        finally{
            if(current){
                GLES30.glFinish();
                synchronized(lock){for(int i=0;i<4;i++){if(readyFence[i]!=0)GLES30.glDeleteSync(readyFence[i]);if(releaseFence[i]!=0)GLES30.glDeleteSync(releaseFence[i]);readyFence[i]=releaseFence[i]=0;}}
                for(MainActivity.Lab.Target t:targets)if(t!=null)t.free();
                if(sharedMetadata){GLES30.glDeleteTextures(2,metaId,0);GLES30.glDeleteTextures(2,metaDepth,0);}
                if(r!=null){
                    if(r.transformCache!=null)r.transformCache.close();
                    for(MainActivity.Lab.Target t:r.low)if(t!=null)t.free();for(MainActivity.Lab.Target t:r.lowReduced)if(t!=null)t.free();
                    for(int p:r.specCPU)if(p!=0)GLES30.glDeleteProgram(p);
                    GLES30.glDeleteBuffers(7,new int[]{r.meshVbo,r.instanceVbo,r.quadVbo,r.indexVbo,r.indexOriginal,r.indexOutward,r.compactVbo},0);
                    GLES30.glDeleteVertexArrays(3,new int[]{r.vao,r.indexedVao,r.quadVao},0);
                    GLES30.glDeleteTextures(1,new int[]{r.dummyTex},0);
                    if(r.queryId!=0)GLES30.glDeleteQueries(1,new int[]{r.queryId},0);if(r.timerSupported)GLES30.glDeleteQueries(r.QN,r.liveQuery,0);
                }
                EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
            }
            if(surf!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surf);
            if(ctx!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,ctx);
            EGL14.eglReleaseThread();
        }
    }
    ImageValidation validateImages(MainActivity.Lab r,MainActivity.Lab.Target[] targets)throws Exception{
        ImageValidation result=new ImageValidation(width,height);int history=-1;float lastT=0,lastA=0;
        for(int frame=0;frame<ImageValidation.FRAMES;frame++){
            if(stop)throw new IllegalStateException("validation cancelled");
            int phase=frame%4,cycle=frame/4,i=phase==0?cycle%2:2+phase%2;
            float t=1.25f+frame/120f,a=fixedYaw+(stress?(float)Math.sin(t*5.2)*.65f:0);
            int meta=metadataPair.destination();MainActivity.Lab.Target dst=targets[i];
            if(sharedMetadata)dst.attachMetadata(metaId[meta],metaDepth[meta]);
            if(phase==0){
                MainActivity.Lab.Target low=r.low[0];float jx=(cycle%2==0?.25f:-.25f)*2/low.w,jy=(cycle%4<2?.25f:-.25f)*2/low.h;
                r.render(low,0,t,a,t,a,null,null,jx,jy,0,0);
                r.render(dst,2,t,a,lastT,lastA,history<0?null:targets[history],low,jx,jy,0,0);
                history=i;lastT=t;lastA=a;if(sharedMetadata)metadataPair.commitReal(meta);
            }else r.render(dst,1,t,a,lastT,lastA,targets[history],null,0,0,0,0);
            result.capture(frame,dst);r.checkGL("validation frame");
        }
        result.releaseBuffer();return result;
    }
    Tick tick(long vsync){
        Tick out=new Tick();
        synchronized(lock){
            out.generated=generated;out.real=realGenerated;generated=realGenerated=0;
            if(!error.isEmpty())throw new IllegalStateException(error);
            int next=slots.peek();boolean ready=next>=0&&signaled(readyFence[next]);
            if(!started&&slots.count>=effectiveDepth&&ready){started=true;clock.reset();grid.reset();}
            if(started&&vsync>0&&vsync!=lastVsync){
                lastVsync=vsync;int due=gridSync?grid.due(vsync,period,displayPeriod):clock.due(vsync,period,period/10);out.vsync=vsync;
                if(due>0){
                    out.missed=due-1;
                    if(ready){
                        int old=slots.held;
                        if(old>=0){long fence=GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE,0);if(fence==0)throw new IllegalStateException("consumer fence");releaseFence[old]=fence;GLES30.glFlush();}
                        GLES30.glDeleteSync(readyFence[next]);readyFence[next]=0;slots.present();out.shown=true;out.stamp=stamp[next];lock.notifyAll();
                    }else{out.repeat=true;if(next<0)emptyMiss++;else{fenceMiss++;if(realSlot[next])realFenceMiss++;else fgFenceMiss++;}if(predictive)reserve.miss(System.nanoTime());}
                }
            }
            out.pending=slots.count;if(slots.held>=0){out.texture=textures[slots.held];out.cropW=cropW[slots.held];out.cropH=cropH[slots.held];}
            if(adaptive&&started){
                windowStarved+=out.repeat?1:0;windowSkipped+=out.missed;
                long n=System.nanoTime();if(windowStart==0)windowStart=n;
                if(n-windowStart>=1000000000L){
                    boolean valid=gpuRealSamples>=4&&gpuFGSamples>=4&&gpuMeasuredTier==tier&&activeMult==requestedMult;
                    production.update(n,windowStarved,windowSkipped);
                    policy.depth=production.depth;
                    policy.update(n,windowStarved,windowSkipped,gpuReal,gpuFG,gpuMeasuredTier,valid,parent.owner.thermal,resolution,dynamicSR?3:2,adaptiveMult,mult,period/1e6);
                    policy.depth=production.depth;tier=policy.tier;depth=production.depth;requestedMult=policy.mult;depthChanges=production.changes;tierChanges=policy.tierChanges;multChanges=policy.multChanges;predictedLoad=policy.predicted;
                    windowStart=n;windowStarved=windowSkipped=0;lock.notifyAll();
                }
            }
        }
        return out;
    }
    long[] diagnostics(){synchronized(lock){return new long[]{queueWaitNs,slotWaitNs,queueWaitCount,slotWaitCount,emptyMiss,fenceMiss,realFenceMiss,fgFenceMiss,reserveFrames[0],reserveFrames[1]};}}
    String diagnosticReport(long[] before){long[] a=diagnostics();if(before!=null)for(int i=0;i<a.length;i++)a[i]-=before[i];double r,f; synchronized(lock){r=reserve.estimate(true);f=reserve.estimate(false);}return String.format(java.util.Locale.US,"Queue-full wait %.1f ms (%d waits) | no-free-slot wait %.1f ms (%d waits) | empty misses %d | fence misses %d (real %d / FG %d) | effective depth frames [%d, %d] | predicted ready Real/FG %.2f/%.2f ms",a[0]/1e6,a[2],a[1]/1e6,a[3],a[4],a[5],a[6],a[7],a[8],a[9],r,f);}
    String memoryReport(){return String.format(java.util.Locale.US,"Output metadata %s | output texture estimate %.2f MiB (RGBA8+RG8+D24 assumed 4 bytes depth)",sharedMetadata?"shared 2 pairs":"private 4 pairs",width*(double)height*(4*4+(sharedMetadata?2:4)*6)/(1024*1024))+" | Transform cache "+(cacheEnabled?"on | builds "+cacheBuilds+" hits "+cacheHits+" | VBO "+(objects*96/1024)+" KiB":"off");}
    void releaseCamera(){frozen=false;loadRepeat=1;}
    int[] counts(){synchronized(lock){return new int[]{depthFrames[0],depthFrames[1],tierFrames[0],tierFrames[1],tierFrames[2],tierFrames[3],multFrames[0],multFrames[1],multFrames[2],depthChanges,tierChanges,multChanges};}}
    String distribution(int[] before){int[] a=counts();if(before!=null)for(int i=0;i<a.length;i++)a[i]-=before[i];return "depth frames "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(a,0,2))+" | tier frames "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(a,2,6))+" | FG mult frames "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(a,6,9))+" | depth/tier/mult switches "+a[9]+"/"+a[10]+"/"+a[11];}
    void close(){
        GLES30.glFinish();stop=true;synchronized(lock){lock.notifyAll();}
        try{worker.join(2500);}catch(InterruptedException e){Thread.currentThread().interrupt();}
        if(worker.isAlive())android.util.Log.w("MobFGSR","producer still closing");
    }
    void abandon(){stop=true;synchronized(lock){lock.notifyAll();}}
}

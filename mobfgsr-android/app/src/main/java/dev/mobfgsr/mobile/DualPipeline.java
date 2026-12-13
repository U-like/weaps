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
    private final int depth,width,height,objects,detail,lights,mult,geometry;
    private final boolean stress,timer,compact,frozen;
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
        int texture,generated,real,missed,pending;boolean shown,repeat;long stamp;
    }
    DualPipeline(MainActivity.Lab p,int queueDepth,long period){
        parent=p;depth=queueDepth;this.period=period;width=p.tw;height=p.th;objects=p.objectCount;detail=p.meshDetail;lights=p.lightCount;mult=p.multiplier;geometry=p.activeGeom;stress=p.stress;fixedYaw=p.frameYaw();frozen=p.pipeTesting;timer=p.appliedLiveTimer;compact=p.compactAvailable;centers=p.centers.clone();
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
            for(int i=0;i<4;i++){targets[i]=new MainActivity.Lab.Target(width,height);textures[i]=targets[i].c;}
            for(int i=0;i<2;i++)r.low[i]=new MainActivity.Lab.Target(r.lw,r.lh);
            r.probeTimer();r.liveTrusted=timer;r.appliedLiveTimer=timer;r.checkGL("dual init");GLES30.glFinish();
            initialized=true;int history=-1,phase=0,sequence=0,li=0;float lastT=0,lastAngle=0;
            long origin=System.nanoTime(),next=origin;
            while(!stop){
                r.pollLive();gpuReal=r.realGpu;gpuFG=r.fgGpu;gpuRealSamples=r.realSamples;gpuFGSamples=r.fgSamples;
                int i;
                synchronized(lock){
                    for(int j=0;j<4;j++)if(slots.state[j]==SharedSlots.RELEASE&&signaled(releaseFence[j])){GLES30.glDeleteSync(releaseFence[j]);releaseFence[j]=0;slots.reclaim(j);}
                    i=slots.acquire(history,depth);
                    if(i<0){try{lock.wait(1);}catch(InterruptedException e){if(stop)break;}continue;}
                }
                long n=System.nanoTime();boolean real=phase==0||history<0;
                if(real&&next<n-2*period)next=n;
                float t=(next-origin)*1e-9f;next+=period;float a=(frozen?fixedYaw:parent.yaw)+(stress?(float)Math.sin(t*5.2)*.65f:0);
                r.beginLive(real);
                if(real){
                    li=1-li;MainActivity.Lab.Target low=r.low[li];float jx=(sequence%2==0?.25f:-.25f)*2/low.w,jy=(sequence%4<2?.25f:-.25f)*2/low.h;sequence++;
                    r.render(low,0,t,a,t,a,null,null,jx,jy,0,0);
                    r.render(targets[i],2,t,a,lastT,lastAngle,history<0?null:targets[history],low,jx,jy,0,0);
                    history=i;lastT=t;lastAngle=a;
                }else r.render(targets[i],1,t,a,lastT,lastAngle,targets[history],null,0,0,0,0);
                r.endLive();long fence=GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE,0);if(fence==0)throw new IllegalStateException("producer fence");
                GLES30.glFlush();
                synchronized(lock){readyFence[i]=fence;stamp[i]=n;slots.publish(i);generated++;if(real)realGenerated++;lock.notifyAll();}
                r.checkGL("dual frame");phase=(phase+1)%mult;
            }
        }catch(Exception e){error=e.toString();}
        finally{
            if(current){
                GLES30.glFinish();
                synchronized(lock){for(int i=0;i<4;i++){if(readyFence[i]!=0)GLES30.glDeleteSync(readyFence[i]);if(releaseFence[i]!=0)GLES30.glDeleteSync(releaseFence[i]);readyFence[i]=releaseFence[i]=0;}}
                for(MainActivity.Lab.Target t:targets)if(t!=null)t.free();
                if(r!=null){
                    for(MainActivity.Lab.Target t:r.low)if(t!=null)t.free();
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
    Tick tick(long vsync){
        Tick out=new Tick();
        synchronized(lock){
            out.generated=generated;out.real=realGenerated;generated=realGenerated=0;
            if(!error.isEmpty())throw new IllegalStateException(error);
            int next=slots.peek();boolean ready=next>=0&&signaled(readyFence[next]);
            if(!started&&slots.count>=depth&&ready){started=true;clock.reset();}
            if(started&&vsync>0&&vsync!=lastVsync){
                lastVsync=vsync;int due=clock.due(vsync,period,period/10);
                if(due>0){
                    out.missed=due-1;
                    if(ready){
                        int old=slots.held;
                        if(old>=0){long fence=GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE,0);if(fence==0)throw new IllegalStateException("consumer fence");releaseFence[old]=fence;GLES30.glFlush();}
                        GLES30.glDeleteSync(readyFence[next]);readyFence[next]=0;slots.present();out.shown=true;out.stamp=stamp[next];lock.notifyAll();
                    }else out.repeat=true;
                }
            }
            out.pending=slots.count;if(slots.held>=0)out.texture=textures[slots.held];
        }
        return out;
    }
    void close(){
        GLES30.glFinish();stop=true;synchronized(lock){lock.notifyAll();}
        try{worker.join(2500);}catch(InterruptedException e){Thread.currentThread().interrupt();}
        if(worker.isAlive())android.util.Log.w("MobFGSR","producer still closing");
    }
    void abandon(){stop=true;synchronized(lock){lock.notifyAll();}}
}

package dev.mobfgsr.mobile;

import android.app.Activity;
import android.os.Bundle;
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
    private TextView status;
    private Lab lab;
    private float lastTouch;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        FrameLayout root=new FrameLayout(this);
        surface=new GLSurfaceView(this);
        surface.setEGLContextClientVersion(3);
        surface.setEGLConfigChooser(8,8,8,8,24,0);
        surface.setPreserveEGLContextOnPause(true);
        root.addView(surface,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(this); top.setOrientation(LinearLayout.VERTICAL);
        top.setBackgroundColor(0xDD091522);
        LinearLayout buttons=new LinearLayout(this);
        status=new TextView(this); status.setTextColor(Color.WHITE); status.setTextSize(12); status.setPadding(12,3,8,3);
        top.addView(status,new LinearLayout.LayoutParams(-1,-2)); top.addView(buttons);
        root.addView(top,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        lab=new Lab(this);
        surface.setRenderer(lab);
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        Button mode=button(buttons,"4 views"); mode.setOnClickListener(v->{lab.mode=(lab.mode+1)%5;mode.setText(Lab.NAMES[lab.mode]);});
        Button auto=button(buttons,"AUTO off"); auto.setOnClickListener(v->{lab.automatic=!lab.automatic;auto.setText(lab.automatic?"AUTO on":"AUTO off");});
        Button stress=button(buttons,"Stress off"); stress.setOnClickListener(v->{lab.stress=!lab.stress;stress.setText(lab.stress?"Stress on":"Stress off");});
        Button bench=button(buttons,"Bench"); bench.setOnClickListener(v->{lab.benchRequested=true;report("Benchmark: synchronized isolated GPU workloads...");});
        surface.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN){lastTouch=e.getX();return true;} if(e.getActionMasked()==MotionEvent.ACTION_MOVE){lab.yaw+= (e.getX()-lastTouch)*0.004f;lastTouch=e.getX();return true;}return true;});
        setContentView(root);
    }
    private Button button(LinearLayout row,String s){Button b=new Button(this);b.setText(s);b.setTextSize(11);b.setMinHeight(0);b.setMinimumHeight(0);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;}
    void report(String s){runOnUiThread(()->status.setText(s));}
    @Override protected void onResume(){super.onResume();if(surface!=null)surface.onResume();}
    @Override protected void onPause(){if(surface!=null)surface.onPause();super.onPause();}

    static final class Lab implements GLSurfaceView.Renderer {
        static final String[] NAMES={"4 views","Native","Low","FG","SR+FG"};
        final MainActivity owner;
        volatile int mode=0; volatile boolean automatic=false,stress=false,benchRequested=false; volatile float yaw=0;
        int w,h,tw,th,lw,lh,vao,scene,blit,idx=0,phase=0,lastMode=-1,tier=0;
        boolean history=false,failed=false,instancing=true;
        int meshVbo,instanceVbo,quadVbo,quadVao,dummyTex; int coverage=0; String renderer="";
        int uniformFallback,uniformId;
        Target nativeT,fgL,fgH,fg75; Target[] low=new Target[2],high=new Target[2];
        float realTime,realYaw,oldJx,oldJy;
        long start,lastTick,reportStart,lastSwitch; int frames,reals,over,under,changes,late,jitterSequence;
        final double[] intervals=new double[120]; int intervalN=0,intervalPos=0;
        String benchmark="";
        Lab(MainActivity a){owner=a;}
        static class Target {
            int f,c,id,d,w,h;
            Target(int width,int height){
                w=width;h=height;int[] q=new int[1];
                GLES30.glGenFramebuffers(1,q,0);f=q[0];GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,f);
                c=tex(GLES30.GL_RGBA8,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,true);
                id=tex(GLES30.GL_R8,GLES30.GL_RED,GLES30.GL_UNSIGNED_BYTE,false);
                d=tex(GLES30.GL_DEPTH_COMPONENT24,GLES30.GL_DEPTH_COMPONENT,GLES30.GL_UNSIGNED_INT,false);
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_TEXTURE_2D,c,0);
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
            void free(){GLES30.glDeleteTextures(3,new int[]{c,id,d},0);GLES30.glDeleteFramebuffers(1,new int[]{f},0);}
        }
        static int shader(int kind,String s){int x=GLES30.glCreateShader(kind);GLES30.glShaderSource(x,s);GLES30.glCompileShader(x);int[] ok=new int[1];GLES30.glGetShaderiv(x,GLES30.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES30.glGetShaderInfoLog(x));return x;}
        static int program(String a,String b){int v=shader(GLES30.GL_VERTEX_SHADER,a),f=shader(GLES30.GL_FRAGMENT_SHADER,b),p=GLES30.glCreateProgram();GLES30.glAttachShader(p,v);GLES30.glAttachShader(p,f);GLES30.glLinkProgram(p);int[] ok=new int[1];GLES30.glGetProgramiv(p,GLES30.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(p));GLES30.glDeleteShader(v);GLES30.glDeleteShader(f);return p;}
        public void onSurfaceCreated(GL10 g,EGLConfig config){
            try{failed=false; scene=program(VS,FS);blit=program(QUAD,BLIT);int[] q=new int[1];GLES30.glGenVertexArrays(1,q,0);vao=q[0];GLES30.glBindVertexArray(vao);
                setupMesh(); instancing=true; coverage=0; renderer=GLES30.glGetString(GLES30.GL_RENDERER);
                checkGL("vertex setup");
                // All textures and buffers from a lost context are invalid.
                nativeT=fgL=fgH=fg75=null;low=new Target[2];high=new Target[2];history=false;lastMode=-1;
                start=System.nanoTime();lastTick=0;reportStart=start;owner.report("OpenGL ES: "+GLES30.glGetString(GLES30.GL_RENDERER));
            }catch(Exception ex){failed=true;owner.report("GPU initialization error: "+ex.getMessage());}
        }
        public void onSurfaceChanged(GL10 g,int width,int height){
            if(failed)return;try{w=width;h=height;
                if(nativeT!=null){nativeT.free();fgL.free();fgH.free();fg75.free();for(Target t:low)t.free();for(Target t:high)t.free();}
                // Fixed render sizes for fair four-way and isolated comparisons.
                tw=Math.max(2,Math.min(960,width/2));th=Math.max(2,Math.round(tw*(height/(float)width)));lw=Math.max(1,tw/2);lh=Math.max(1,th/2);
                nativeT=new Target(tw,th);fgH=new Target(tw,th);fg75=new Target(Math.max(1,tw*3/4),Math.max(1,th*3/4));fgL=new Target(lw,lh);
                for(int i=0;i<2;i++){low[i]=new Target(lw,lh);high[i]=new Target(tw,th);}
                history=false;phase=0;idx=0;lastMode=-1;
                // Warm all shader paths and render targets before timed rendering.
                testGeometry();
                render(low[0],0,0,0,0,0,null,null,0,0,0,0);
                render(high[0],2,0,0,0,0,null,low[0],0,0,0,0);
                render(fgL,1,.016f,0,0,0,low[0],null,0,0,0,0);
                render(fgH,1,.016f,0,0,0,high[0],null,0,0,0,0);
                render(fg75,1,.016f,0,0,0,high[0],null,0,0,0,0);
                checkGL("warmup");
                if(visible(low[0])<2||visible(high[0])<2||visible(fgL)<2||visible(fgH)<2||visible(fg75)<2)throw new IllegalStateException("SR/FG self-test: blank target");
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);
                GLES30.glFinish();lastTick=0;
            }catch(Exception ex){failed=true;owner.report("GPU framebuffer error: "+ex.getMessage());}
        }
        static FloatBuffer floats(float[] data){
            FloatBuffer b=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(data).position(0);return b;
        }
        int upload(float[] data){int[] q=new int[1];GLES30.glGenBuffers(1,q,0);GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,q[0]);GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,data.length*4,floats(data),GLES30.GL_STATIC_DRAW);return q[0];}
        void setupMesh(){
            float[][] vertices={{-1,-1,-1},{1,-1,-1},{1,1,-1},{-1,1,-1},{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}};
            int[] indices={0,3,2,0,2,1,4,5,6,4,6,7,0,4,7,0,7,3,1,2,6,1,6,5,0,1,5,0,5,4,3,7,6,3,6,2};
            float[][] normals={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,-1,0},{0,1,0}};
            float[] mesh=new float[216];for(int k=0;k<36;k++){System.arraycopy(vertices[indices[k]],0,mesh,k*6,3);System.arraycopy(normals[k/6],0,mesh,k*6+3,3);}
            GLES30.glBindVertexArray(vao);
            meshVbo=upload(mesh);GLES30.glEnableVertexAttribArray(0);GLES30.glVertexAttribPointer(0,3,GLES30.GL_FLOAT,false,24,0);
            GLES30.glEnableVertexAttribArray(1);GLES30.glVertexAttribPointer(1,3,GLES30.GL_FLOAT,false,24,12);
            float[] ids=new float[144];for(int k=0;k<ids.length;k++)ids[k]=k;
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
        float[] matrix(float t,float a){float[] v=new float[16],p=new float[16],vp=new float[16];float ang=.25f*t+a;
            float radius=17;Matrix.setLookAtM(v,0,(float)Math.sin(ang)*radius,9.4f,(float)Math.cos(ang)*radius,0,1,0,0,1,0);
            Matrix.perspectiveM(p,0,53,tw/(float)th,.3f,85);Matrix.multiplyMM(vp,0,p,0,v,0);return vp;}
        int u(int p,String n){return GLES30.glGetUniformLocation(p,n);}
        void i(String n,int v){GLES30.glUniform1i(u(scene,n),v);}
        void f(String n,float v){GLES30.glUniform1f(u(scene,n),v);}
        void v2(String n,float x,float y){GLES30.glUniform2f(u(scene,n),x,y);}
        void sampler(String n,int unit,int t){GLES30.glActiveTexture(GLES30.GL_TEXTURE0+unit);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,t==0?dummyTex:t);i(n,unit);}
        void render(Target dst,int kind,float now,float angle,float prev,float prevAngle,Target hist,Target lr,float jx,float jy,float pjx,float pjy){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,dst.f);GLES30.glViewport(0,0,dst.w,dst.h);
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);GLES30.glDepthMask(true);GLES30.glDepthFunc(GLES30.GL_LESS);
            GLES30.glClearBufferfv(GLES30.GL_COLOR,0,new float[]{.045f,.075f,.12f,1},0);
            GLES30.glClearBufferfv(GLES30.GL_COLOR,1,new float[]{0,0,0,0},0);
            GLES30.glClearBufferfv(GLES30.GL_DEPTH,0,new float[]{1},0);
            GLES30.glUseProgram(scene);
            GLES30.glUniformMatrix4fv(u(scene,"vp"),1,false,matrix(now,angle),0);
            GLES30.glUniformMatrix4fv(u(scene,"oldVP"),1,false,matrix(prev,prevAngle),0);
            f("t",now);f("oldT",prev);i("kind",kind);i("valid",hist!=null?1:0);v2("jitter",kind==0?jx:0,kind==0?jy:0);v2("oldJitter",pjx,pjy);
            v2("lrJitter",jx,jy);v2("size",dst.w,dst.h);
            // Bind only non-target textures. Invalid-history paths never sample these.
            sampler("histColor",0,hist==null?0:hist.c);sampler("histDepth",1,hist==null?0:hist.d);sampler("histId",2,hist==null?0:hist.id);
            sampler("lrColor",3,lr==null?0:lr.c);sampler("lrDepth",4,lr==null?0:lr.d);sampler("lrId",5,lr==null?0:lr.id);
            GLES30.glBindVertexArray(vao);GLES30.glUniform1i(uniformFallback,instancing?0:1);
            if(instancing)GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES,0,36,144);
            else {GLES30.glDisableVertexAttribArray(2);GLES30.glVertexAttrib1f(2,0);for(int k=0;k<144;k++){GLES30.glUniform1i(uniformId,k);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,36);}GLES30.glEnableVertexAttribArray(2);}
        }
        void show(Target t,int x,int y,int width,int height){
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0);GLES30.glViewport(x,y,width,height);GLES30.glDisable(GLES30.GL_DEPTH_TEST);GLES30.glUseProgram(blit);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,t.c);GLES30.glUniform1i(u(blit,"image"),0);GLES30.glBindVertexArray(quadVao);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);
        }
        Target currentFG;
        void step(int m,float t,float a,boolean real){
            boolean compare=m==0,needLow=m!=1,needHigh=compare||m==4,needFG=compare||m==3||m==4;
            if(compare||m==1)render(nativeT,0,t,a,t,a,null,null,0,0,0,0);
            if(!needLow)return;
            if(real||!history){
                int next=1-idx;float jx=needHigh?((jitterSequence%2==0?.25f:-.25f)*2/lw):0,jy=needHigh?((jitterSequence%4<2?.25f:-.25f)*2/lh):0;jitterSequence++;
                render(low[next],0,t,a,t,a,null,null,jx,jy,0,0);
                if(needHigh)render(high[next],2,t,a,realTime,realYaw,history?high[idx]:null,low[next],jx,jy,0,0);
                idx=next;realTime=t;realYaw=a;oldJx=jx;oldJy=jy;history=true;reals++;
            }else if(needFG){
                if(compare||m==3)render(fgL,1,t,a,realTime,realYaw,low[idx],null,0,0,oldJx,oldJy);
                if(needHigh){currentFG=tier==0?fgH:fg75;render(currentFG,1,t,a,realTime,realYaw,high[idx],null,0,0,0,0);}
            }
        }
        void drawViews(int m,boolean real){
            if(m==0){int a=w/2,b=h/2;show(nativeT,0,b,a,h-b);show(low[idx],a,b,w-a,h-b);show(real?low[idx]:fgL,0,0,a,b);show(real?high[idx]:currentFG,a,0,w-a,b);}
            else if(m==1)show(nativeT,0,0,w,h);
            else if(m==2)show(low[idx],0,0,w,h);
            else if(m==3)show(real?low[idx]:fgL,0,0,w,h);
            else show(real?high[idx]:currentFG,0,0,w,h);
        }
        void adjust(long n,double dt,boolean real,int m){
            if(!automatic){tier=0;over=under=0;return;}
            if(!real||m!=4||dt<=0||dt>200)return;
            if(dt>21.5){over++;under=0;}else if(dt<18){under++;over=0;}else{over=under=0;}
            if(n-lastSwitch<2500000000L)return;
            if(tier==0&&over>=(stress?24:12)){tier=1;changes++;lastSwitch=n;over=under=0;}
            else if(tier==1&&under>=90){tier=0;changes++;lastSwitch=n;over=under=0;}
        }
        void bench(){
            StringBuilder b=new StringBuilder("Bench (render only, no vsync): ");int saved=tier;tier=0;
            for(int m=1;m<=4;m++){history=false;idx=0;step(m,1,0,true);GLES30.glFinish();long t0=System.nanoTime();
                for(int k=0;k<16;k++)step(m,1+k/60f,0,m<3||k%2==0);
                GLES30.glFinish();double ms=(System.nanoTime()-t0)/1e6;b.append(String.format(Locale.US,"%s %.1f fps  ",NAMES[m],16000/ms));
            }
            tier=saved;history=false;phase=0;lastMode=-1;lastTick=0;benchmark=b.toString();owner.report(benchmark);
        }
        public void onDrawFrame(GL10 g){
            if(failed||nativeT==null)return;
            try{
                if(benchRequested){benchRequested=false;bench();}
                long n=System.nanoTime();double dt=lastTick==0?0:(n-lastTick)/1e6;lastTick=n;
                int m=mode;if(m!=lastMode){history=false;phase=0;over=under=0;lastMode=m;}
                boolean real=m==1||m==2||phase==0||!history;
                if(real)adjust(n,dt,true,m);
                float t=(n-start)*1e-9f;float a=yaw+(stress?(float)Math.sin(t*5.2)*.65f:0);
                step(m,t,a,real);drawViews(m,real);
                phase=(phase+1)%2;frames++;
                if(dt>0&&dt<1000){intervals[intervalPos++%intervals.length]=dt;intervalN=Math.min(intervalN+1,intervals.length);if(dt>25)late++;}
                if(n-reportStart>=1000000000L){double seconds=(n-reportStart)*1e-9;double[] v=java.util.Arrays.copyOf(intervals,intervalN);java.util.Arrays.sort(v);double p99=intervalN==0?0:v[(int)Math.ceil(intervalN*.99)-1];
                    String s=String.format(Locale.US,"%s | %.1f callbacks/s | real %.1f/s | P99 %.1f ms | HR %d%% | changes %d | late %d | %dx%d / %dx%d",NAMES[m],frames/seconds,(m==1?frames:reals)/seconds,p99,tier==0?100:75,changes,late,tw,th,lw,lh);
                    s+=" | scene "+coverage+"% | "+(instancing?"VBO instanced":"VBO fallback");
                    if(m==0)s+="  |  TL Native  TR Low  BL FG  BR SR+FG";
                    if(!benchmark.isEmpty())s+="\n"+benchmark;
                    owner.report(s);frames=reals=late=0;reportStart=n;
                }
            }catch(Exception e){failed=true;owner.report("Rendering error: "+e.getMessage());}
        }

        static final String QUAD="""
        #version 300 es
        layout(location=0) in vec2 pos;out vec2 uv;
        void main(){uv=pos*.5+.5;gl_Position=vec4(pos,0,1);}
        """;
        static final String BLIT="""
        #version 300 es
        precision highp float;in vec2 uv;uniform sampler2D image;out vec4 outColor;
        void main(){outColor=texture(image,uv);}
        """;
        static final String VS="""
        #version 300 es
        precision highp float;precision highp int;
        uniform mat4 vp,oldVP;uniform float t,oldT;uniform vec2 jitter,oldJitter;
        out vec3 world,normal,localP;out vec4 oldClip;flat out int oid;
        layout(location=0) in vec3 meshPos;layout(location=1) in vec3 meshNormal;layout(location=2) in float instanceId;
        uniform int useUniformId,drawId;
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
            else {float k=float(id-129);float a=time*1.25+k*.48;pos=vec3(sin(a)*9.,.45,cos(a)*9.);s=vec3(.5,.4,.8);r=-a;}
            q=p*s;q.xz=rot(r)*q.xz;q+=pos;nn=n;nn.xz=rot(r)*nn.xz;
        }
        void main(){int id=useUniformId!=0?drawId:int(instanceId+.5);vec3 p=meshPos,n=meshNormal,old,unused;
            transform(id,t,p,n,world,normal);transform(id,oldT,p,n,old,unused);localP=p;oid=id+1;
            gl_Position=vp*vec4(world,1);gl_Position.xy+=jitter*gl_Position.w;oldClip=oldVP*vec4(old,1);oldClip.xy+=oldJitter*oldClip.w;}
        """;
        static final String FS="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int kind,valid;uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            float id=texelFetch(ids,p,0).r*255.;float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
            return abs(id-float(oid))<.5&&abs(z-want)<max(.12,want*.015);
        }
        bool gather(highp sampler2D col,highp sampler2D dep,highp sampler2D ids,vec2 uv,float d,out vec3 c){
            c=vec3(0);if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            vec2 p=uv*vec2(textureSize(dep,0))-.5;ivec2 ip=ivec2(floor(p));vec2 q=fract(p);float total=0.;
            for(int y=0;y<2;y++)for(int x=0;x<2;x++){ivec2 s=ip+ivec2(x,y);float w=(x==0?1.-q.x:q.x)*(y==0?1.-q.y:q.y);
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
            int count=full?24:3;
            for(int j=0;j<24;j++){if(j>=count)break;float s=float(j);vec3 light=vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*(.09+.04*sin(s+vec3(0,2,4)))*w;}
            return clamp(result,0.,1.);
        }
        void main(){
            idOut=vec4(float(oid)/255.,0,0,1);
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

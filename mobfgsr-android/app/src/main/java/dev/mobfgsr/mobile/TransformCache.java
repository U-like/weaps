package dev.mobfgsr.mobile;
import android.opengl.GLES30;
/** GPU object parameter cache. Three VBOs keep current and history time separate.
 * Same procedural parameter source, no CPU hash approximation. Indexed non-compacted only.
 */
final class TransformCache {
    final int[] buffers=new int[3],bits=new int[3];final boolean[] valid=new boolean[3];
    final int[] programs=new int[3];final int count;int feedback,vao,uniform;
    int next=0,current=-1,previous=-1;long builds,hits;
    static String parameters(){
        String s=ShaderBank.VS[0];int a=s.indexOf("void transform("),b=s.indexOf("q=p*s;",a);
        if(a<0||b<0)throw new IllegalStateException("transform source");
        String body=s.substring(s.indexOf('{',a)+1,b);
        return "void parameters(int id,float time,out vec3 position,out vec3 scale,out vec2 cs){"+body+"position=pos;scale=s;cs=vec2(cos(r),sin(r));}\n";
    }
    static String vertex(int k){
        String s=ShaderBank.VS[k];int a=s.indexOf("void transform("),b=s.indexOf("void main()",a);
        if(a<0||b<0)throw new IllegalStateException("vertex source");
        String attrs="layout(location=3) in vec3 cachedPos;layout(location=4) in vec3 cachedScale;layout(location=5) in vec2 cachedCS;\n"+
        "layout(location=6) in vec3 previousPos;layout(location=7) in vec3 previousScale;layout(location=8) in vec2 previousCS;\n"+
        "void cached(vec3 p,vec3 n,vec3 pos,vec3 scale,vec2 cs,out vec3 q,out vec3 nn){q=p*scale;mat2 r=mat2(cs.x,cs.y,-cs.y,cs.x);q.xz=r*q.xz;q+=pos;nn=n;nn.xz=r*nn.xz;}\n";
        String main=s.substring(b).replace("transform(id,t,p,n,world,normal)","cached(p,n,cachedPos,cachedScale,cachedCS,world,normal)").replace("transform(id,oldT,p,n,old,unused)","cached(p,n,previousPos,previousScale,previousCS,old,unused)");
        if(main.contains("transform("))throw new IllegalStateException("uncached transform");
        return s.substring(0,a)+attrs+main;
    }
    TransformCache(int count){
        this.count=count;
        try{
            for(int i=0;i<3;i++)programs[i]=MainActivity.Lab.program(vertex(i),ShaderBank.CPU[i]);
            String source=ShaderBank.VS[0];String prefix=source.substring(0,source.indexOf("void transform("));
            String vsrc=prefix+parameters()+"out vec3 positionOut;out vec3 scaleOut;out vec2 csOut;void main(){parameters(gl_VertexID,t,positionOut,scaleOut,csOut);gl_Position=vec4(0,0,0,1);}";
            int v=MainActivity.Lab.shader(GLES30.GL_VERTEX_SHADER,vsrc),f=MainActivity.Lab.shader(GLES30.GL_FRAGMENT_SHADER,"#version 300 es\nprecision highp float;out vec4 c;void main(){c=vec4(0);}");
            feedback=GLES30.glCreateProgram();GLES30.glAttachShader(feedback,v);GLES30.glAttachShader(feedback,f);
            GLES30.glTransformFeedbackVaryings(feedback,new String[]{"positionOut","scaleOut","csOut"},GLES30.GL_INTERLEAVED_ATTRIBS);GLES30.glLinkProgram(feedback);
            int[] q=new int[1];GLES30.glGetProgramiv(feedback,GLES30.GL_LINK_STATUS,q,0);GLES30.glDeleteShader(v);GLES30.glDeleteShader(f);if(q[0]==0)throw new IllegalStateException(GLES30.glGetProgramInfoLog(feedback));
            uniform=GLES30.glGetUniformLocation(feedback,"t");GLES30.glGenVertexArrays(1,q,0);vao=q[0];GLES30.glGenBuffers(3,buffers,0);
            for(int b:buffers){GLES30.glBindBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,b);GLES30.glBufferData(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,count*32,null,GLES30.GL_DYNAMIC_COPY);}
            GLES30.glBindBuffer(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0);
        }catch(RuntimeException e){close();throw e;}
    }
    int ensure(float t,int protect){
        int key=Float.floatToIntBits(t);
        for(int i=0;i<3;i++)if(valid[i]&&bits[i]==key){hits++;return i;}
        int i=next;while(i==protect)i=(i+1)%3;next=(i+1)%3;
        GLES30.glBindVertexArray(vao);GLES30.glUseProgram(feedback);GLES30.glUniform1f(uniform,t);
        GLES30.glBindBufferBase(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,buffers[i]);GLES30.glEnable(GLES30.GL_RASTERIZER_DISCARD);
        GLES30.glBeginTransformFeedback(GLES30.GL_POINTS);GLES30.glDrawArrays(GLES30.GL_POINTS,0,count);GLES30.glEndTransformFeedback();GLES30.glDisable(GLES30.GL_RASTERIZER_DISCARD);GLES30.glBindBufferBase(GLES30.GL_TRANSFORM_FEEDBACK_BUFFER,0,0);
        valid[i]=true;bits[i]=key;builds++;return i;
    }
    void prepare(float t,float old,boolean history){
        // Keep history buffer pinned while building current; LR and SR share current.
        previous=history?ensure(old,-1):-1;current=ensure(t,previous);
        if(previous<0)previous=current;
    }
    void bind(){bindPair(buffers[current],3);bindPair(buffers[previous],6);}
    static void bindPair(int b,int loc){
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER,b);
        for(int j=0;j<3;j++){GLES30.glEnableVertexAttribArray(loc+j);GLES30.glVertexAttribPointer(loc+j,j==2?2:3,GLES30.GL_FLOAT,false,32,j==0?0:j==1?12:24);GLES30.glVertexAttribDivisor(loc+j,1);}
    }
    void reset(){java.util.Arrays.fill(valid,false);next=0;builds=hits=0;}
    void close(){for(int p:programs)if(p!=0)GLES30.glDeleteProgram(p);if(feedback!=0)GLES30.glDeleteProgram(feedback);GLES30.glDeleteBuffers(3,buffers,0);if(vao!=0)GLES30.glDeleteVertexArrays(1,new int[]{vao},0);}
}

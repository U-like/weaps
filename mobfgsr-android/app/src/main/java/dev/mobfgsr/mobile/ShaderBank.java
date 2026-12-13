package dev.mobfgsr.mobile;
final class ShaderBank {
    static final String LEGACY_VS="""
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
            else if(id<144){float k=float(id-129);float a=time*1.25+k*.48;pos=vec3(sin(a)*9.,.45,cos(a)*9.);s=vec3(.5,.4,.8);r=-a;}
            else {float k=float(id-144);float x=hash(k+17.)*26.-13.,z=hash(k+31.)*26.-13.;float h=.06+hash(k+12.)*.18;pos=vec3(x,h+hash(k+8.)*3.,z);s=vec3(.06+hash(k+7.)*.10,h,.06+hash(k+3.)*.12);if(id%7==0){pos.x+=sin(time+k)*.5;r=time*.7+k;}}
            q=p*s;q.xz=rot(r)*q.xz;q+=pos;nn=n;nn.xz=rot(r)*nn.xz;
        }
        void main(){int id=useUniformId!=0?drawId:int(instanceId+.5);vec3 p=meshPos,n=meshNormal,old,unused;
            transform(id,t,p,n,world,normal);transform(id,oldT,p,n,old,unused);localP=p;oid=id+1;
            gl_Position=vp*vec4(world,1);gl_Position.xy+=jitter*gl_Position.w;oldClip=oldVP*vec4(old,1);oldClip.xy+=oldJitter*oldClip.w;}
        """;
    static final String LEGACY_FS="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int kind,valid,lightCount;uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*(.09+.04*sin(s+vec3(0,2,4)))*w;}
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
    static final String VS0="""
        #version 300 es
        precision highp float;precision highp int;
        uniform mat4 vp,oldVP;uniform float t,oldT;uniform vec2 jitter,oldJitter;
        out vec3 world,normal,localP;out vec4 oldClip;flat out int oid;
        layout(location=0) in vec3 meshPos;layout(location=1) in vec3 meshNormal;layout(location=2) in float instanceId;
        uniform int useUniformId,drawId,valid;const int kind=0;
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
    static final String GLSL0="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=0;uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*(.09+.04*sin(s+vec3(0,2,4)))*w;}
            return clamp(result,0.,1.);
        }
        void main(){
            idOut=vec4(float(oid%256)/255.,float(oid/256)/255.,0,1);
            color=vec4(shade(true),1);return;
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
    static final String CPU0="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=0;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
            return clamp(result,0.,1.);
        }
        void main(){
            idOut=vec4(float(oid%256)/255.,float(oid/256)/255.,0,1);
            color=vec4(shade(true),1);return;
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
    static final String VS1="""
        #version 300 es
        precision highp float;precision highp int;
        uniform mat4 vp,oldVP;uniform float t,oldT;uniform vec2 jitter,oldJitter;
        out vec3 world,normal,localP;out vec4 oldClip;flat out int oid;
        layout(location=0) in vec3 meshPos;layout(location=1) in vec3 meshNormal;layout(location=2) in float instanceId;
        uniform int useUniformId,drawId,valid;const int kind=1;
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
    static final String GLSL1="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=1;uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*(.09+.04*sin(s+vec3(0,2,4)))*w;}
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
    static final String CPU1="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=1;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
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
    static final String VS2="""
        #version 300 es
        precision highp float;precision highp int;
        uniform mat4 vp,oldVP;uniform float t,oldT;uniform vec2 jitter,oldJitter;
        out vec3 world,normal,localP;out vec4 oldClip;flat out int oid;
        layout(location=0) in vec3 meshPos;layout(location=1) in vec3 meshNormal;layout(location=2) in float instanceId;
        uniform int useUniformId,drawId,valid;const int kind=2;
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
    static final String GLSL2="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=2;uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=vec3(sin(s*2.41+t*.45)*9.,3.5+sin(s),cos(s*2.41+t*.45)*9.);
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*(.09+.04*sin(s+vec3(0,2,4)))*w;}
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
    static final String CPU2="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=2;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        bool match(highp sampler2D depth,highp sampler2D ids,ivec2 p,float d){
            ivec2 sz=textureSize(depth,0);if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 code=texelFetch(ids,p,0).rg*255.;float id=floor(code.x+.5)+256.*floor(code.y+.5);float z=linearZ(texelFetch(depth,p,0).r),want=linearZ(d);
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
            int count=full?lightCount:min(3,lightCount);
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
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
    static final String DEPTH1="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=1;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        vec2 depthKey(float d){float want=linearZ(d);return vec2(want,max(.12,want*.015));}
        bool matchKey(highp sampler2D depth,highp sampler2D ids,ivec2 p,ivec2 sz,vec2 code,vec2 key){
            if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 stored=texelFetch(ids,p,0).rg*255.;
            if(any(greaterThanEqual(abs(stored-code),vec2(.5))))return false;
            float den=85.3-(texelFetch(depth,p,0).r*2.-1.)*84.7;
            return abs(51.-key.x*den)<key.y*den;
        }
        bool gather(highp sampler2D col,highp sampler2D dep,highp sampler2D ids,vec2 uv,float d,out vec3 c){
            c=vec3(0);if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            ivec2 sz=textureSize(dep,0);vec2 code=vec2(float(oid%256),float(oid/256)),key=depthKey(d);vec2 p=uv*vec2(sz)-.5;ivec2 ip=ivec2(floor(p));vec2 q=fract(p);float total=0.;
            for(int y=0;y<2;y++)for(int x=0;x<2;x++){ivec2 s=ip+ivec2(x,y);float w=(x==0?1.-q.x:q.x)*(y==0?1.-q.y:q.y);
              if(matchKey(dep,ids,s,sz,code,key)){c+=texelFetch(col,s,0).rgb*w;total+=w;}}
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
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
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
            if(ok&&lrOK){vec3 lo=cur,hi=cur;ivec2 sz=textureSize(lrColor,0),s=ivec2(uv*vec2(sz));vec2 code=vec2(float(oid%256),float(oid/256)),key=depthKey(gl_FragCoord.z);
               for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){ivec2 p=s+ivec2(x,y);if(matchKey(lrDepth,lrId,p,sz,code,key)){vec3 q=texelFetch(lrColor,p,0).rgb;lo=min(lo,q);hi=max(hi,q);}}
               cur=mix(cur,clamp(old,lo,hi),.72);}
            color=vec4(cur,1);
        }
        """;
    static final String DEPTH2="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=2;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        vec2 depthKey(float d){float want=linearZ(d);return vec2(want,max(.12,want*.015));}
        bool matchKey(highp sampler2D depth,highp sampler2D ids,ivec2 p,ivec2 sz,vec2 code,vec2 key){
            if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 stored=texelFetch(ids,p,0).rg*255.;
            if(any(greaterThanEqual(abs(stored-code),vec2(.5))))return false;
            float den=85.3-(texelFetch(depth,p,0).r*2.-1.)*84.7;
            return abs(51.-key.x*den)<key.y*den;
        }
        bool gather(highp sampler2D col,highp sampler2D dep,highp sampler2D ids,vec2 uv,float d,out vec3 c){
            c=vec3(0);if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            ivec2 sz=textureSize(dep,0);vec2 code=vec2(float(oid%256),float(oid/256)),key=depthKey(d);vec2 p=uv*vec2(sz)-.5;ivec2 ip=ivec2(floor(p));vec2 q=fract(p);float total=0.;
            for(int y=0;y<2;y++)for(int x=0;x<2;x++){ivec2 s=ip+ivec2(x,y);float w=(x==0?1.-q.x:q.x)*(y==0?1.-q.y:q.y);
              if(matchKey(dep,ids,s,sz,code,key)){c+=texelFetch(col,s,0).rgb*w;total+=w;}}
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
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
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
            if(ok&&lrOK){vec3 lo=cur,hi=cur;ivec2 sz=textureSize(lrColor,0),s=ivec2(uv*vec2(sz));vec2 code=vec2(float(oid%256),float(oid/256)),key=depthKey(gl_FragCoord.z);
               for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){ivec2 p=s+ivec2(x,y);if(matchKey(lrDepth,lrId,p,sz,code,key)){vec3 q=texelFetch(lrColor,p,0).rgb;lo=min(lo,q);hi=max(hi,q);}}
               cur=mix(cur,clamp(old,lo,hi),.72);}
            color=vec4(cur,1);
        }
        """;
    static final String FUSED2="""
        #version 300 es
        precision highp float;precision highp int;
        in vec3 world,normal,localP;in vec4 oldClip;flat in int oid;
        uniform int valid,lightCount;const int kind=2;uniform vec4 lightPos[64],lightColor[64];uniform vec2 size,lrJitter;uniform float t;
        uniform highp sampler2D histColor,histDepth,histId,lrColor,lrDepth,lrId;
        layout(location=0) out vec4 color;layout(location=1) out vec4 idOut;
        float linearZ(float d){return .6*85./(85.3-(d*2.-1.)*84.7);}
        vec2 depthKey(float d){float want=linearZ(d);return vec2(want,max(.12,want*.015));}
        bool matchKey(highp sampler2D depth,highp sampler2D ids,ivec2 p,ivec2 sz,vec2 code,vec2 key){
            if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,sz)))return false;
            vec2 stored=texelFetch(ids,p,0).rg*255.;
            if(any(greaterThanEqual(abs(stored-code),vec2(.5))))return false;
            float den=85.3-(texelFetch(depth,p,0).r*2.-1.)*84.7;
            return abs(51.-key.x*den)<key.y*den;
        }
        bool gather(highp sampler2D col,highp sampler2D dep,highp sampler2D ids,vec2 uv,float d,out vec3 c){
            c=vec3(0);if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            ivec2 sz=textureSize(dep,0);vec2 code=vec2(float(oid%256),float(oid/256)),key=depthKey(d);vec2 p=uv*vec2(sz)-.5;ivec2 ip=ivec2(floor(p));vec2 q=fract(p);float total=0.;
            for(int y=0;y<2;y++)for(int x=0;x<2;x++){ivec2 s=ip+ivec2(x,y);float w=(x==0?1.-q.x:q.x)*(y==0?1.-q.y:q.y);
              if(matchKey(dep,ids,s,sz,code,key)){c+=texelFetch(col,s,0).rgb*w;total+=w;}}
            if(total<.25)return false;c/=total;return true;
        }
        // The 2x2 bilinear footprint lies inside the 3x3 clip neighborhood.
        // Keep row-major accumulation order and the original minimum valid weight.
        bool gatherClip(vec2 uv,float d,out vec3 cur,out vec3 lo,out vec3 hi){
            cur=vec3(0);lo=vec3(1);hi=vec3(0);
            if(any(lessThan(uv,vec2(0)))||any(greaterThanEqual(uv,vec2(1)))||d<0.||d>1.)return false;
            ivec2 sz=textureSize(lrDepth,0),center=ivec2(uv*vec2(sz));
            vec2 p=uv*vec2(sz)-.5,q=fract(p),code=vec2(float(oid%256),float(oid/256)),key=depthKey(d);
            ivec2 ip=ivec2(floor(p));float total=0.;
            for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
                ivec2 tap=center+ivec2(x,y);
                if(matchKey(lrDepth,lrId,tap,sz,code,key)){
                    vec3 v=texelFetch(lrColor,tap,0).rgb;lo=min(lo,v);hi=max(hi,v);
                    ivec2 delta=tap-ip;
                    if(all(greaterThanEqual(delta,ivec2(0)))&&all(lessThanEqual(delta,ivec2(1)))){
                        float w=(delta.x==0?1.-q.x:q.x)*(delta.y==0?1.-q.y:q.y);cur+=v*w;total+=w;
                    }
                }
            }
            if(total<.25)return false;
            cur/=total;lo=min(lo,cur);hi=max(hi,cur);return true;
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
            for(int j=0;j<64;j++){if(j>=count)break;float s=float(j);vec3 light=lightPos[j].xyz;
              vec3 d=light-world;float ds=dot(d,d);float w=max(dot(n,normalize(d)),0.)/(1.+ds*.16);result+=base*lightColor[j].xyz*w;}
            return clamp(result,0.,1.);
        }
        void main(){
            idOut=vec4(float(oid%256)/255.,float(oid/256)/255.,0,1);
            if(kind==0){color=vec4(shade(true),1);return;}
            vec3 old=vec3(0);bool ok=false;
            if(valid==1&&oldClip.w>0.){vec3 ndc=oldClip.xyz/oldClip.w;ok=gather(histColor,histDepth,histId,ndc.xy*.5+.5,ndc.z*.5+.5,old);}
            if(kind==1){color=vec4(ok?old:shade(false),1);return;}
            vec2 uv=gl_FragCoord.xy/size+lrJitter*.5;vec3 cur;
            vec3 lo,hi;
            bool lrOK;
            if(ok)lrOK=gatherClip(uv,gl_FragCoord.z,cur,lo,hi);
            else lrOK=gather(lrColor,lrDepth,lrId,uv,gl_FragCoord.z,cur);
            if(!lrOK)cur=shade(false);
            else if(ok)cur=mix(cur,clamp(old,lo,hi),.72);
            color=vec4(cur,1);
        }
        """;
    static final String[] VS={VS0,VS1,VS2},GLSL={GLSL0,GLSL1,GLSL2},CPU={CPU0,CPU1,CPU2};
}

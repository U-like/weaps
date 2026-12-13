package dev.mobfgsr.mobile;
final class Geometry {
    static final int MAX=10000;
    static final int[][] FACES={{2,0,-1},{2,0,1},{0,2,-1},{0,2,1},{1,0,-1},{1,0,1}};
    static final class Mesh {
        final float[] vertices;final short[] original,outward;
        Mesh(int d){
            int side=d+1,per=side*side;vertices=new float[6*per*6];original=new short[36*d*d];outward=new short[original.length];
            int k=0,j=0;
            for(int f=0;f<6;f++){int fixed=FACES[f][0],a=FACES[f][1],b=3-fixed-a,sign=FACES[f][2];
                for(int y=0;y<=d;y++)for(int x=0;x<=d;x++){
                    float[] p=new float[3];p[fixed]=sign;p[a]=-1+2f*x/d;p[b]=-1+2f*y/d;
                    vertices[k++]=p[0];vertices[k++]=p[1];vertices[k++]=p[2];vertices[k++]=fixed==0?sign:0;vertices[k++]=fixed==1?sign:0;vertices[k++]=fixed==2?sign:0;
                }
                int winding=((a+1)%3==b)?1:-1;
                for(int y=0;y<d;y++)for(int x=0;x<d;x++){
                    int q=f*per+y*side+x;int[] tri={q,q+1,q+side+1,q,q+side+1,q+side};
                    for(int t=0;t<6;t+=3){original[j]=(short)tri[t];original[j+1]=(short)tri[t+1];original[j+2]=(short)tri[t+2];
                        outward[j]=(short)tri[t];outward[j+1]=(short)tri[t+(winding==sign?1:2)];outward[j+2]=(short)tri[t+(winding==sign?2:1)];j+=3;}
                }
            }
        }
    }
    // Extract homogeneous clip planes with jitter added to x/y before clip.
    static void planes(float[] m,float jx,float jy,float[] out){
        for(int k=0;k<6;k++){int row=k/2;float sign=(k%2==0)?1:-1;float jitter=row==0?jx:row==1?jy:0;
            float a=m[3]+sign*(m[row]+jitter*m[3]),b=m[7]+sign*(m[4+row]+jitter*m[7]),c=m[11]+sign*(m[8+row]+jitter*m[11]),d=m[15]+sign*(m[12+row]+jitter*m[15]);
            float inv=(float)(1/Math.sqrt(a*a+b*b+c*c));int i=k*4;out[i]=a*inv;out[i+1]=b*inv;out[i+2]=c*inv;out[i+3]=d*inv;
        }
    }
    static boolean visible(float x,float y,float z,float radius,float[] p){
        for(int i=0;i<24;i+=4)if(p[i]*x+p[i+1]*y+p[i+2]*z+p[i+3]<-radius)return false;
        return true;
    }
    // First 144 objects are always submitted. Small procedural objects use GPU-generated
    // centers at t=0; radius 1.65 covers rotation, scale, max +/-1 displacement and margin.
    static int compact(float[] centers,int count,float[] planes,float[] out){
        int n=0;for(int id=0;id<count;id++){
            int i=id*3;if(id<144||!Float.isFinite(centers[i])||!Float.isFinite(centers[i+1])||!Float.isFinite(centers[i+2])||
                visible(centers[i],centers[i+1],centers[i+2],1.65f,planes))out[n++]=id;
        }return n;
    }
}

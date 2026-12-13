package dev.mobfgsr.mobile;
public final class GeometryTest {
    static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
    public static void main(String[] args){
        for(int d=1;d<=3;d++){
            Geometry.Mesh m=new Geometry.Mesh(d);ok(m.vertices.length==6*(d+1)*(d+1)*6&&m.original.length==36*d*d,"mesh counts d"+d);
            for(int j=0;j<m.outward.length;j+=3){int a=m.outward[j]*6,b=m.outward[j+1]*6,c=m.outward[j+2]*6;float[] v=m.vertices;
                float ux=v[b]-v[a],uy=v[b+1]-v[a+1],uz=v[b+2]-v[a+2],vx=v[c]-v[a],vy=v[c+1]-v[a+1],vz=v[c+2]-v[a+2];
                if((uy*vz-uz*vy)*v[a+3]+(uz*vx-ux*vz)*v[a+4]+(ux*vy-uy*vx)*v[a+5]<=0)throw new AssertionError("winding");
                int[] orig={m.original[j],m.original[j+1],m.original[j+2]},out={m.outward[j],m.outward[j+1],m.outward[j+2]};java.util.Arrays.sort(orig);java.util.Arrays.sort(out);if(!java.util.Arrays.equals(orig,out))throw new AssertionError("triangle identity");
            }
        }
        ok(true,"outward triangles and identical topology");
        float[] p=new float[24],identity={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};Geometry.planes(identity,0,0,p);
        ok(Geometry.visible(0,0,0,.1f,p)&&!Geometry.visible(2,0,0,.1f,p)&&Geometry.visible(1.1f,0,0,.2f,p),"frustum sphere");
        Geometry.planes(identity,.2f,0,p);ok(!Geometry.visible(.95f,0,0,.01f,p)&&Geometry.visible(-1.1f,0,0,.01f,p),"jitter planes");
        float[] centers=new float[3*146],out=new float[146];centers[144*3]=10;centers[145*3]=0;Geometry.planes(identity,0,0,p);
        int n=Geometry.compact(centers,146,p,out);ok(n==145&&out[143]==143&&out[144]==145,"stable IDs and conservative prefix");
    }
}

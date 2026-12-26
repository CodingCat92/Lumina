// Offline miniature renderer for Lumina. Run rebuild.sh on Linux with g++ and libwebp.
// All coordinates are in animal space: x forward, y up, z to the animal's right.
// Rig and movement are independent of the illustrated portraits in the sanctuary.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdio>
#include <cstdint>
#include <cstdlib>
#include <string>
#include <vector>
extern "C" size_t WebPEncodeRGBA(const uint8_t*, int, int, int, float, uint8_t**);
extern "C" void WebPFree(void*);
using namespace std;
constexpr double tau=6.28318530718;
struct V {
    double x,y,z;
    V operator+(V b)const{return {x+b.x,y+b.y,z+b.z};}
    V operator-(V b)const{return {x-b.x,y-b.y,z-b.z};}
    V operator*(double k)const{return {x*k,y*k,z*k};}
    V unit()const{return *this*(1./sqrt(x*x+y*y+z*z+1e-14));}
    V cross(V b)const{return {y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x};}
    double dot(V b)const{return x*b.x+y*b.y+z*b.z;}
};
V rgb(int c){return {double(c>>16),double((c>>8)&255),double(c&255)};}
V mix(V a,V b,double t){return a*(1-t)+b*t;}
V up={0,1,0},side={0,0,1},X={1,0,0},black=rgb(0x160e12),ink=rgb(0x362438),
  cream=rgb(0xffdfb1),gold=rgb(0xe8a843),silver=rgb(0xd8dfff),white={255,255,255};
constexpr int N=192,S=2,R=N*S,A=10*N;
struct Pixel {float depth=-9;uint8_t r=0,g=0,b=0;};
Pixel plane[R*R];uint8_t atlas[A*A*4];
double ca,sa,scale,phase,t,breathe,cy,origin;
int species,stage;bool idle;
int channel(double value){return int(clamp(value,0.,255.)+.5);}
V cam(V p){double z=sa*p.x+ca*p.z;return {p.x*ca-p.z*sa,p.y*.98-z*.199,z*.98+p.y*.199};}
inline void put(int x,int y,float z,V c,int rad) {
    for(int j=y;j<=y+rad;j++)for(int i=x;i<=x+rad;i++){
        if((unsigned)i>=R||(unsigned)j>=R)continue;
        auto& p=plane[j*R+i]; if(z<p.depth)continue;
        p={z,(uint8_t)channel(c.x),(uint8_t)channel(c.y),(uint8_t)channel(c.z)};
    }
}
unsigned seed;
double uniform(){seed=1664525u*seed+1013904223u;return (seed>>8)/16777216.;}
// Each fibre grows from a stationary sample on the posed surface. Warm key,
// blue sky fill and a glancing gold edge light stay fixed in camera space.
void strand(V p,V n,V c,double fur,V comb,double metal){
    V q=cam(p),m=cam(n);
    if(m.z<-.16)return;
    const double sun=max(0.,m.dot({.47,.8,.36})),shine=max(0.,m.dot({.31,.53,.789}));
    const double rim=max(0.,1.-max(0.,m.z)*2.)*max(.0,.56+.42*m.y-.5*m.x);
    double noise=uniform(),vignette=clamp(.94+.37*q.z+.15*p.y,.58,1.15);
    double spec=pow(shine,metal>.1?26:9);
    V lit=(c*(.46+.64*sun)+V{7,15,28}*(1-sun)+V{130,99,51}*rim
        +white*(spec*(metal+.046)))*(vignette*(.79+.41*noise));
    if(metal>1.5)lit=c*(1.1+noise*.34);
    double x=q.x*scale+R*.5,y=cy-q.y*scale;
    put(int(x),int(y),q.z,lit,1);
    if(fur>0){
        V d=cam((n*.55+comb+V{uniform()-.5,uniform()-.5,uniform()-.5}*.35).unit())*(fur*(.28+uniform()*.84));
        double length=max(abs(d.x),abs(d.y))*scale;
        int steps=int(length)+1;
        V end=lit*(.7+noise*.7)+cream*(rim*.43);
        for(int i=1;i<=steps;i++){
            double f=double(i)/steps;
            put(int(x+d.x*f*scale),int(y-d.y*f*scale),q.z+d.z*f+.002,mix(lit,end,f),0);
        }
    }
}
// Ellipsoid aligned with its local x axis. Deterministic spiral samples do
// not crawl over the fur when a joint changes direction.
void part(V p,V r,V c,double fur=0,V comb={-.6,-.7,0},double metal=0,V axis=X,V az=side){
    V u=axis.unit(),v=az.cross(u).unit(),w=u.cross(v);
    int count=max(65,int((r.x*r.y+r.y*r.z+r.z*r.x)*scale*scale*4.7));
    double a=1,b=0;
    for(int i=0;i<count;i++){
        double h=2.*(i+.5)/count-1,rad=sqrt(1-h*h);
        V xx=u*h,yy=v*(rad*a),zz=w*(rad*b);
        strand(p+xx*r.x+yy*r.y+zz*r.z,(xx*(1/r.x)+yy*(1/r.y)+zz*(1/r.z)).unit(),c,fur,comb,metal);
        double an=-.737368879*a-.675490294*b;b=.675490294*a-.737368879*b;a=an;
    }
}
void tube(V p,V end,double r,double tip,V color,double hair=0,double metal=0){
    V axis=end-p,u=axis.unit(),v=(abs(u.z)>.94?up:side).cross(u).unit(),w=u.cross(v);
    double len=sqrt(axis.dot(axis));int rings=max(3,int(len*scale)+1),count=max(6,int(tau*max(r,tip)*scale));
    for(int i=0;i<=count;i++){
        double a=tau*i/count;V normal=v*cos(a)+w*sin(a);
        for(int j=0;j<=rings;j++){
            double t=double(j)/rings;
            strand(p+axis*t+normal*(r+(tip-r)*t),normal,color,hair,u,metal);
        }
    }
}
void gem(V p,double size,V c,double metal=.8){part(p,{size,size,size},c,0,{},metal);}
void leaf(V p,V end,double width,V color,V normal=side,double hair=0,double metal=0){
    V d=end-p;part((p+end)*.5,{sqrt(d.dot(d))*.54,width,width*.48},color,hair,d.unit(),metal,d,normal);
}
void tuft(V p,V d,double radius,V c){tube(p,p+d,radius,.002,c,.012);}
V bend(V hip,V ankle,double a,double b,int dir){
    V d=ankle-hip;double l=sqrt(d.dot(d)),s=(l*l+a*a-b*b)/(2*l);
    return hip+d.unit()*s+side.cross(d).unit()*(dir*sqrt(max(.001,a*a-s*s)));
}
V brown=rgb(0xbd682e),red=rgb(0xd65a1e),charcoal=rgb(0x352333),water=rgb(0x59d7dc),lilac=rgb(0xad82ef),jade=rgb(0x64aa45);
void eyes(V pos,V ray,double r,V iris) {
    gem(pos,r*1.14,ink,.1);gem(pos+ray*r*.35,r*.9,iris);
    gem(pos+ray*r*.78,r*.63,black);
    gem(pos+ray*r+V{.18,.39,.2}*r,r*.28,white,2.);
}
void brooch(V p,V hue,double r){
    gem(p,r*1.12,black);gem(p+X*.007,r,gold);gem(p+X*(r*.4),r*.75,hue,1.7);
}
void cloak(V origin,V base,double len,V color){
    for(int i=-5;i<=5;i++){
        double h=i*.2;
        V root=origin+side*(.14*h)-up*(.06*h*h);
        V last=root;
        for(int j=1;j<=7;j++){
            double f=j/7.;
            V p=root+V{-f*len,.05*sin(f*5-t)*f+.045*f+.08*sin(f*3)-.14*h*h*f,.08*h*f};
            p=p+base*f;
            tube(last,p,(i==-5||i==5)?.014:.025,.024,abs(i)==5?gold:color,0,abs(i)==5?.4:.0);
            last=p;
        }
    }
}
void paws(V hip,bool front,int s,V body,bool deer,bool otter){
    double p=fmod(phase+(front?0:.56)+(s<0?.5:0.),1.);
    // The paw is planted over the first half stride. Toe-off, recovery and
    // heel contact flex the wrist and the hock independently.
    double k=max(0.,(p-.51)/.49),lift=idle?0:pow(max(0.,sin(k*tau/2)),1.5);
    double reach=idle?s*.054:(k==0?.5-p/.51:-.5+k-.12*sin(k*tau));
    double h=deer?.205:otter?.08:.155;
    V foot={hip.x+reach*(deer?.48:otter?.28:.36)+(front?.054:-.025),.045+h*lift,s*(deer?.083:.096)};
    V wrist=foot+V{(front?-.028:-.082)-.038*lift,(deer?.21:otter?.06:.12)-.03*lift,0};
    V knee=bend(hip,wrist,deer?.245:otter?.122:.18,deer?.245:otter?.129:.183,front?-1:1);
    V dark=deer?rgb(0x633924):rgb(0x3c2422);
    double size=deer?.73:1;
    V upper=knee-hip;part((hip+knee)*.5,{.5*sqrt(upper.dot(upper))+.04,(front?.062:.085)*size,.064*size},body,.024,upper.unit(),0,upper);
    tube(knee,wrist,.043*size,.027*size,deer?body:mix(body,dark,.72),.008);
    gem(knee,.043*size,body,0);gem(wrist,.03*size,dark,0);
    tube(wrist,foot,.028*size,.02*size,dark,.005);
    part(foot+X*.015,{deer?.039:.055,.027,.032},deer?ink:dark,.006,X,0,{1,-lift*.45,0});
    if(stage>=2){gem(mix(knee,wrist,.74),.033*size,gold);gem(mix(knee,wrist,.62),.036*size,gold);}
}
void beast(){
    bool fox=species==0,deer=species==3,otter=species==4;
    V body=fox?red:(deer?rgb(0xaa6434):rgb(0x8c6349));
    if(stage==3)body=mix(body,otter?water:cream,.32);
    double y=(deer?.63:otter?.268:.453)+(idle?.009*breathe:.034*cos(t*2+.45));
    V hip={deer?-.28:-.155,y-.003,0},chest={deer?.117:.208,y+.03,0};
    if(otter&&stage==3){chest.y+=.115;hip.y-=.03;}
    part(mix(hip,chest,.5),{deer?.335:.31,.157,.148},body,.03);
    part(hip,{.149,.168,.135},body,.04);
    part(chest,{.145,.162,.148},body,.038);
    if(otter&&stage==3){
        V fin=hip;
        for(int i=1;i<=15;i++){
            double u=i/15.;V q=hip+V{-.62*u,-.19*sin(u*3.3+t)*u,.08*cos(u*3+t)};
            tube(fin,q,.148-i*.007,.14-i*.007,mix(rgb(0x398a9b),water,u),.016,.36);fin=q;
        }
        for(int i=-5;i<=5;i++)leaf(fin,fin+V{-.16,.052*i+.066*sin(t*2),0},.034,mix(water,white,.6*abs(i)/5.));
    }else{
        for(int s:{-1,1}){
            paws(hip+V{.0,.0,.077*s},false,s,body,deer,otter);
            paws(chest+V{.0,-.013,.077*s},true,s,body,deer,otter);
        }
    }
    if(fox){
        int n=stage==1?1:stage==2?3:7;
        for(int a=0;a<n;a++){
            double spread=(a-n*.5+.5)/n*2,angle=.41+spread*.65+(stage-1)*.172;
            V last=hip+V{-.053,.015,0};
            for(int i=1;i<=14;i++){
                double f=i/14.,osc=(idle?.06:.10)*sin(3*f-t);
                V q=hip+V{-.05-.476*f*cos(angle),f*(.55*sin(angle)+osc)-.073*sin(4*f),.25*spread*f+f*.092*sin(t-3*f)};
                double r=(n>1?.061:.082)*(.25+.81*sin(2.94*f));
                tube(last,q,r,r*.94,i<11?mix(brown,body,f):cream,.035);last=q;
            }
        }
    }else if(deer){
        tuft(hip+V{-.07,.073,0},V{-.156,.074,0},.071,cream);
        for(int s:{1,-1})for(int i=0;i<18;i++){
            double x=-.245+uniform()*.34,h=uniform()*.084;
            gem({x,y+.026+h,s*(.168-.48*h)},.012,cream,0);
        }
    }else if(stage<3){
        V last=hip;
        for(int i=1;i<=13;i++){
            double f=i/13.;V q=hip+V{-.616*f,.075*f*sin(t-f*5)-.103*sin(f*3),.15*f*sin(t+f)};
            tube(last,q,.096-i*.006,.09-i*.006,body,.015);last=q;
        }
    }
    V head=chest+V{deer?.192:.195,(deer?.306:otter?.102:.164)+.018*sin(t*2+.72),.021*cos(t)};
    if(idle)head=head+V{-.02,.041+.025*breathe,.042};
    tube(chest,head,.129,deer?.073:.107,body,.029);
    part(mix(chest,head,.51)+V{.048,-.021,0},{.163,.095,.113},cream,.036,{-1,-1,0},0,head-chest);
    if(stage>=2)cloak(chest+V{-.008,.151,0},{0,-.032,0},deer?.57:.48,deer?rgb(0x2a5535):rgb(0x31315b));
    V band=mix(chest,head,.37);
    for(int s:{-1,1}){
        V strap=band+side*(s*.136);
        tube(strap+V{-.078,.07,0},strap+V{.086,-.066,0},.019,.02,gold,0,.7);
        brooch(strap,fox?lilac:deer?jade:water,stage>1?.04:.026);
    }
    part(head,{.14,.122,.119},body,.019);
    V jaw=head+V{.116,-.036,0};
    part(jaw,{otter?.072:.108,.063,.071},cream,.015);
    part(jaw+up*.026,{otter?.069:.11,.044,.058},body,.011);
    gem(jaw+V{otter?.068:.108,.011,0},.026,black,.18);
    for(int s:{-1,1}){
        V ear=head+V{-.05,.071,.074*s},tip=ear+V{deer?-.137:-.041,deer?.094:.151,.055*s};
        if(!otter){
            tuft(ear,tip-ear,.059,fox?ink:body);
            tuft(ear+V{.015,.009,.009*s},(tip-ear)*.84,.045,body);
            leaf(ear+X*.048,tip+X*.006,.026,cream);
        }else gem(ear,.033,body);
        V eye=head+V{.082,.021,.081*s};eyes(eye,V{.59,0,.808*s},.021,gold);
        leaf(head+V{.084,.055,.086*s},head+V{.013,.063,.113*s},.011,cream);
        if(otter)for(int j=0;j<4;j++)tube(jaw+V{.039,-.012,.059*s},jaw+V{-.093,-.055+.018*j,.158*s},.002,.0008,cream);
        if(deer||stage==3){
            V root=head+V{.0,.103,s*.049};
            double h=deer?.063*stage+.046:.089;
            V peak=root+V{-.076,h,.132*s};tube(root,peak,.023,.005,gold,0,.5);
            for(int i=0;i<=stage;i++){
                V a=mix(root,peak,.34+.21*i);
                V b=a+V{.046*cos(i*3.),.063,s*.041};
                tube(a,b,.012,.003,gold,0,.5);
                if(deer)leaf(b,b+V{.093*cos(i*3.),.026,.018*s},.034,stage==3?gold:jade,side,.002,.25);
                if(stage==3)gem(b,.014,cream,1.8);
            }
        }
    }
}


// Primary feathers and wing fingers lag behind the humerus in the upstroke.
void flight(){
    bool owl=species==2;
    V coat=owl?rgb(0x825c40):rgb(0x67529e);
    V edge=owl?rgb(0xcbad7f):rgb(0xc189fd);
    if(stage>=2)coat=owl?rgb(0x34436b):rgb(0x494092);
    if(stage==3)edge=owl?cream:lilac;
    double amp=idle?.09:1,beat=amp*cos(t),rise=idle?.012*breathe:-.064*sin(t);
    V core={.004,rise,0},head=core+V{owl?.226:.405,owl?.128:.163,0};
    part(core,{.308,.155,.145},coat,.031);
    part(core+V{.041,-.072,0},{.22,.14,.132},owl?cream:rgb(0xa68bbd),.021);
    tube(core,head,.139,owl?.123:.083,coat,.018);
    if(!owl){
        V last=core-X*.21;
        for(int i=1;i<=19;i++){
            double f=i/19.;V q=core+V{-.21-.68*f,-.12*f+.126*f*sin(4*f-t),.13*f*cos(t-f*4)};
            tube(last,q,.129-.006*i,.123-.006*i,coat,.001,.23);
            if(i%2==1)tuft(q,V{-.068,.144-.005*i,0},.028,edge);
            last=q;
        }
        for(int j=-1;j<2;j++)leaf(last,last+V{-.067,.059*j,0},.031,edge);
    }else{
        for(int j=-4;j<=4;j++)leaf(core-X*.19,core+V{-.49-.06*cos(j*.45),-.076+.06*beat,.056*j},.058,abs(j)%2?edge:coat,up,.009);
    }
    for(int s:{-1,1}){
        V thigh=core+V{-.102,-.094,.073*s};
        V foot=thigh+V{-.125,-.136+.035*beat,.022*s};
        tube(thigh,foot,.077,.034,coat,owl?.033:.005);
        for(int a=-1;a<=1;a++)tuft(foot+side*(.018*a),V{-.075,-.036,.013*a},.015,gold);
        V root=core+V{.11,.07,.092*s};
        double theta=idle?.72:.22+.96*beat;
        double beta=idle?.23:.08+amp*1.12*cos(t-.65);
        V elbow=root+V{-.156,.285*sin(theta),s*.285*cos(theta)};
        V wrist=elbow+V{.139,.248*sin(beta),s*.248*cos(beta)};
        tube(root,elbow,.088,.061,coat,.021);tube(elbow,wrist,.067,.039,coat,.014);
        // The contour of a bat wing is scalloped between its long digits.
        for(int j=0;j<=32;j++){
            double f=j/32.,b=beta+.26*sin(t-.7)*amp-.19*f;
            V stem=f<.5?mix(root,elbow,f*2):mix(elbow,wrist,f*2-1);
            double outer=f*f*(owl?.46:.51),sweep=owl?.471+.13*f-.16*pow(f,6):.47+.21*f-.435*pow(f,4);
            if(!owl)sweep-=.06*abs(sin(tau*f*3));
            V end=stem+V{-sweep,.05*sin(t-.47)*amp+outer*sin(b)-.05,s*outer*cos(b)};
            V feather=owl?mix(edge,coat,j%3?.89:.43):mix(ink,lilac,.45+.25*cos(6*tau*f));
            if(stage==3&&j%6==0)feather=gold;
            if(owl){
                leaf(stem,end,.053,feather,up,.011);
                leaf(mix(stem,end,.07),mix(stem,end,.66),.054,coat,up,.011);
                leaf(mix(stem,end,.04),mix(stem,end,.42),.052,j%2?edge:coat,up,.01);
            }else{
                tube(stem,end,.042,.026,feather,0,.12);
                if(j%5==0)tube(stem+up*.02,end+up*.02,.032,.006,stage==3?gold:edge,0,.35);
            }
        }
        if(stage>=2){gem(wrist,.045,gold);gem(wrist+up*.015,.033,lilac,1.8);}
    }
    if(owl){
        part(head,{.164,.166,.197},coat,.021);
        for(int s:{-1,1}){
            V eye=head+V{.125,.02,.088*s};
            part(eye,{.052,.101,.089},edge,.022);eyes(eye+X*.043,V{.817,0,.577*s},.045,gold);
            leaf(eye+V{.018,.034,.0},head+V{.06,.169+.03*stage,.20*s},.039,coat,side,.024);
        }
        tuft(head+V{.16,0,0},V{.054,-.082,0},.042,gold);
    }else{
        part(head,{.162,.109,.115},coat,.012);
        tube(head,head+V{.214,-.036,0},.105,.056,coat,.0,.15);
        for(int s:{-1,1}){
            V eye=head+V{.063,.041,.093*s};
            eyes(eye,{.62,0,s*.784},.027,water);
            for(int j=0;j<3;j++)
                tuft(eye+V{-.08,.018-.041*j,0},V{-.174,.12+.037*stage-.081*j,.064*s},.039,j==0&&stage==3?gold:edge);
            gem(head+V{.206,.005,s*.04},.013,black);
        }
    }
    brooch(core+V{.211,-.133,0},owl?gold:lilac,.054);
    if(stage==3)for(int j=-2;j<=2;j++){
        V p=head+V{0,owl?.167:.108,.052*j};
        tuft(p,V{-.039,.102-abs(j)*.021,0},.024,gold);
        gem(p+up*.045,.013,lilac,2.);
    }
}
const char* names[]={"fenn","drako","nyx","milo","nami"};
void render(int view,int frame){
    fill_n(plane,R*R,Pixel{});seed=3323;
    idle=frame>=20;phase=idle?(frame-20)*.2:frame*.05;t=tau*phase;breathe=sin(t);
    double angle=std::array<double,4>{.16,.65,1.14,1.570796}[view];
    ca=cos(angle);sa=sin(angle);
    const bool flies=species==1||species==2;
    const double factor[5]={.578,.429,.413,.486,.513};
    scale=factor[species]*R;
    cy=R*(flies?.49:species==4&&stage==3?.701:.83);
    if(flies)flight();else beast();
    int index=view*25+frame;
    for(int y=0;y<N;y++)for(int x=0;x<N;x++){
        V c={};int n=0;
        for(int j=0;j<S;j++)for(int i=0;i<S;i++){
            auto p=plane[(y*S+j)*R+x*S+i];
            if(p.depth>-9){c=c+V{double(p.r),double(p.g),double(p.b)};n++;}
        }
        int p=((y+N*(index/10))*A+x+N*(index%10))*4;
        if(!n)continue;
        c=c*(1./n);
        atlas[p]=channel(c.x);atlas[p+1]=channel(c.y);atlas[p+2]=channel(c.z);atlas[p+3]=channel(255.*n/(S*S));
    }
}
int main(int argc,char** argv){
    if(argc!=4)return 2;
    species=atoi(argv[1]);stage=atoi(argv[2]);
    if(species<0||species>4||stage<1||stage>3)return 2;
    for(int i=0;i<4;i++)for(int f=0;f<25;f++)render(i,f);
    uint8_t* bytes=nullptr;size_t len=WebPEncodeRGBA(atlas,A,A,A*4,89,&bytes);
    string name=string(argv[3])+"/walk_"+names[species]+"_"+to_string(stage)+".webp";
    FILE* out=fopen(name.c_str(),"wb");
    if(!out||!len||fwrite(bytes,1,len,out)!=len)return 1;
    fclose(out);WebPFree(bytes);
    printf("%s (%zu bytes)\n",name.c_str(),len);
}

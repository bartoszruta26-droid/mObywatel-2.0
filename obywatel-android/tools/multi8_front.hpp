// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Restricted to the pinned single-batch Multi8 encoder.
#include <random>
#include <numeric>
using D=vector<int>;
using F=vector<float>;
static int vol(const D& d,int lo=0,int hi=100){
    long long n=1;
    for(int i=lo;i<min(hi,int(d.size()));i++){check(d[i]>=0);n*=d[i];check(n<=64000000);}
    return int(n);
}
static int axis(int x,int n){if(x<0)x+=n;check(x>=0&&x<n);return x;}
struct T {
    D d; F x;
    T()=default;
    explicit T(D shape,float v=0):d(shape),x(vol(d),v){}
    T(D shape,F data):d(shape),x(move(data)){check(vol(d)==int(x.size()));}
    int rank()const{return d.size();}
    int size()const{return x.size();}
    D ints()const{return D(x.begin(),x.end());}
    D coords(int idx)const{
        D c(rank());
        for(int i=rank()-1;i>=0;i--){c[i]=idx%d[i];idx/=d[i];}
        return c;
    }
    int at(const D& c)const{
        int u=0;
        for(int i=0;i<rank();i++)u=u*d[i]+(d[i]==1?0:axis(c.at(c.size()-rank()+i),d[i]));
        return u;
    }
};
static D broad(D a,D b){
    if(a.size()<b.size())swap(a,b);
    for(int i=1;i<=int(b.size());i++){
        auto &v=a[a.size()-i];int w=b[b.size()-i];
        if(v==1)v=w;else check(w==1||w==v);
    }
    return a;
}
static pair<T,T> front(ggml_context *ctx,const J &graph,D ids,int sid,F scales,mt19937 &rng,const F &embedding={}){
    map<string,T> v;
    int len=ids.size();
    v["input"]=T({1,len},F(ids.begin(),ids.end()));
    v["input_lengths"]=T({1},len);v["scales"]=T({3},scales);v["sid"]=T({1},sid);
    map<string,int> uses;
    for(auto &node:graph.at("nodes"))for(auto &name:node[1])uses[name.get<string>()]++;
    auto weight=[&](string key){
        auto t=ggml_get_tensor(ctx,graph.at("params").at(key)[0].get<string>().c_str());
        check(t && t->type==GGML_TYPE_F32);return t;
    };
    normal_distribution<float> noise;
    int step=0;
    for(auto &node:graph.at("nodes")){
        string op=node[0],dest=node[2][0];
        auto &args=node[1], &p=node[3];
        try{
        auto get=[&](int i)->const T&{
            string key=args.at(i);
            if(!v.count(key)){
                auto w=weight(key);auto data=(float*)w->data;
                v[key]=T(graph.at("params").at(key)[1].get<D>(),F(data,data+ggml_nelements(w)));
                if(key=="emb_g.weight"&&!embedding.empty()){
                    check(embedding.size()==512&&sid>=0&&sid<8);
                    copy(embedding.begin(),embedding.end(),v[key].x.begin()+sid*512);
                }
            }
            return v.at(key);
        };
        T empty;
        const T &a=(args.empty()?empty:get(0));
        const T &b=(args.size()<2||op=="Conv"||args[1]==""?empty:get(1));
        T y;
        int r=a.rank(),ax=p.value("axis",0);
        if(ax<0)ax+=r;
        if(op=="Constant")y=T(p.at("dims").get<D>(),p.at("value").get<F>());
        else if(op=="Shape")y=T({r},F(a.d.begin(),a.d.end()));
        else if(op=="ConstantOfShape")y=T(a.ints(),p.contains("value")?p["value"][0].get<float>():0.f);
        else if(op=="Range"){
            F data;float delta=get(2).x.at(0);check(delta!=0);
            for(float f=a.x.at(0);delta>0?f<b.x.at(0):f>b.x.at(0);f+=delta){check(data.size()<100000);data.push_back(f);}
            y=T({int(data.size())},data);
        }else if(op=="Reshape"||op=="Unsqueeze"||op=="Squeeze"){
            y=a;
            if(op=="Reshape"){
                D d=b.ints();int infer=-1;
                for(int i=0;i<int(d.size());i++){
                    if(d[i]==0)d[i]=a.d.at(i);
                    if(d[i]==-1){infer=i;d[i]=1;}
                }
                if(infer>=0){check(vol(d)>0);d[infer]=a.size()/vol(d);}
                y.d=d;
            }else{
                D axes=b.ints();
                if(op=="Unsqueeze"){
                    for(auto &i:axes)i=axis(i,r+axes.size());
                    sort(axes.begin(),axes.end());
                    for(int i:axes)y.d.insert(y.d.begin()+i,1);
                }else{
                    D d;
                    for(int i=0;i<r;i++)if(a.d[i]!=1||(!axes.empty()&&none_of(axes.begin(),axes.end(),[&](int j){return axis(j,r)==i;})))d.push_back(a.d[i]);
                    y.d=d;
                }
            }
            check(vol(y.d)==a.size());
        }else if(op=="Conv"){
            auto w=weight(args[1]);auto bias=args.size()>2?weight(args[2]):nullptr;
            if(p.at("group")==1){
                Signal in(a.d.at(1),a.d.at(2));in.x=a.x;
                auto o=conv(in,w,bias,p,false);y=T({1,o.c,o.t},move(o.x));
            }else{
                y=a;int n=a.d.at(2),d=p["dilations"][0];check(w->ne[0]==3&&bias);
                for(int i=0;i<a.size();i++){
                    int c=i/n;float sum=((float*)bias->data)[c];
                    for(int j=-1;j<=1;j++)if(i%n+j*d>=0&&i%n+j*d<n)sum+=a.x[i+j*d]*((float*)w->data)[3*c+j+1];
                    y.x[i]=sum;
                }
            }
        }else if(op=="MatMul"){
            int m=a.d.at(r-2),k=a.d.back(),n=b.d.back();
            check(k==b.d.at(b.rank()-2));
            T aa=a,bb=b;aa.d.resize(r-2);bb.d.resize(b.rank()-2);
            D d=broad(aa.d,bb.d);T batches(d);
            d.push_back(m);d.push_back(n);y=T(d);
            for(int i=0;i<batches.size();i++){
                auto c=batches.coords(i);
                product(false,m,n,k,a.x.data()+aa.at(c)*m*k,b.x.data()+bb.at(c)*k*n,y.x.data()+i*m*n);
            }
        }else if(op=="Concat"||op=="Split"){
            int count=vol(a.d,0,ax),tail=vol(a.d,ax+1);
            if(op=="Concat"){
                D d=a.d;d.at(ax)=0;
                for(int i=0;i<int(args.size());i++)d[ax]+=get(i).d.at(ax);
                y=T(d);int pos=0;
                for(int j=0;j<count;j++)for(int i=0;i<int(args.size());i++){
                    auto &s=get(i);int width=s.d[ax]*tail;
                    copy_n(s.x.begin()+j*width,width,y.x.begin()+pos);pos+=width;
                }
            }else{
                int start=0;
                for(int i=0;i<int(node[2].size());i++){
                    D d=a.d;d[ax]=b.size()?int(b.x.at(i)):a.d[ax]/node[2].size();
                    T piece(d);int width=d[ax]*tail;
                    for(int j=0;j<count;j++)copy_n(a.x.begin()+j*a.d[ax]*tail+start,width,piece.x.begin()+j*width);
                    start+=width;
                    if(!i)y=move(piece);else v[node[2][i].get<string>()]=move(piece);
                }
            }
        }else if(op=="Slice"||op=="Pad"||op=="Transpose"){
            D d=a.d,start(r),stride(r,1),perm(r);iota(perm.begin(),perm.end(),0);
            float fill=0;
            if(op=="Pad"){
                if(args.size()>2&&args[2]!="")fill=get(2).x.at(0);
                for(int i=0;i<r;i++){start[i]=-b.x.at(i);d[i]+=b.x[i]+b.x.at(i+r);}
            }else if(op=="Transpose"){
                perm=p.at("perm").get<D>();
                for(int i=0;i<r;i++)d[i]=a.d.at(perm.at(i));
            }else{
                for(int i=0;i<b.size();i++){
                    int j=args.size()>3?axis(int(get(3).x.at(i)),r):i;
                    int s=args.size()>4?int(get(4).x.at(i)):1;check(s);
                    int n=d.at(j),l=b.x.at(i),u=get(2).x.at(i);
                    if(l<0)l+=n;
                    if(u<0)u+=n;
                    l=clamp(l,0,max(0,s>0?n:n-1));u=clamp(u,s>0?0:-1,n);
                    start[j]=l;stride[j]=s;d[j]=max(0,((u-l)*(s>0?1:-1)+abs(s)-1)/abs(s));
                }
            }
            y=T(d,fill);
            for(int i=0;i<y.size();i++){
                D c=y.coords(i),src(r);bool ok=true;
                for(int j=0;j<r;j++){int t=start[j]+c[j]*stride[j];src[perm[j]]=t;ok&=t>=0&&t<a.d[perm[j]];}
                if(ok)y.x[i]=a.x.at(a.at(src));
            }
        }else if(op=="Gather"){
            D d=a.d;d.erase(d.begin()+ax);d.insert(d.begin()+ax,b.d.begin(),b.d.end());
            y=T(d);int tail=vol(a.d,ax+1);
            for(int i=0;i<y.size();i++){
                int j=axis(int(b.x.at(i/tail%b.size())),a.d[ax]);
                y.x[i]=a.x.at((i/tail/b.size()*a.d[ax]+j)*tail+i%tail);
            }
        }else if(op=="GatherElements"){
            y=b;
            for(int i=0;i<b.size();i++){auto c=b.coords(i);c.at(ax)=b.x[i];y.x[i]=a.x.at(a.at(c));}
        }else if(op=="NonZero"){
            D indices;
            for(int i=0;i<a.size();i++)if(a.x[i])indices.push_back(i);
            y=T({r,int(indices.size())});
            for(int i=0;i<int(indices.size());i++){
                auto c=a.coords(indices[i]);
                for(int j=0;j<r;j++)y.x[j*indices.size()+i]=c[j];
            }
        }else if(op=="GatherND"||op=="ScatterND"){
            int depth=b.d.back(),width=vol(a.d,depth);D d=b.d;d.pop_back();
            int rows=vol(d);d.insert(d.end(),a.d.begin()+depth,a.d.end());
            y=op=="ScatterND"?a:T(d);
            for(int i=0;i<rows;i++){
                int idx=0;
                for(int j=0;j<depth;j++)idx=idx*a.d[j]+axis(int(b.x.at(i*depth+j)),a.d[j]);
                for(int j=0;j<width;j++){
                    if(op=="ScatterND")y.x.at(idx*width+j)=get(2).x.at(i*width+j);
                    else y.x.at(i*width+j)=a.x.at(idx*width+j);
                }
            }
        }else if(op=="ReduceMax"){
            check(a.size());y=T(D{},*max_element(a.x.begin(),a.x.end()));
        }else if(op=="ReduceMean"||op=="ReduceSum"||op=="CumSum"||op=="Softmax"){
            if(op=="ReduceSum"&&b.size()>1){
                D d=a.d,axes=b.ints();
                for(int &j:axes)j=axis(j,r);
                sort(axes.rbegin(),axes.rend());
                for(int j:axes)d.erase(d.begin()+j);
                y=T(d);
                for(int i=0;i<a.size();i++){
                    auto c=a.coords(i);
                    for(int j:axes)c.erase(c.begin()+j);
                    y.x.at(y.at(c))+=a.x[i];
                }
            }else if(op=="ReduceSum"&&!b.size())y=T(D{},accumulate(a.x.begin(),a.x.end(),0.f));
            else{
                int j=(op=="ReduceMean"||op=="Softmax")?r-1:axis(b.x.at(0),r);
                int tail=vol(a.d,j+1),n=a.d[j];
                D d=a.d;if(op=="ReduceMean")d[j]=1;if(op=="ReduceSum")d.erase(d.begin()+j);
                y=T(d);
                for(int u=0;u<vol(a.d,0,j);u++)for(int t=0;t<tail;t++){
                    int base=u*n*tail+t;float sum=0,peak=-INFINITY;
                    if(op=="Softmax")for(int z=0;z<n;z++)peak=max(peak,a.x[base+z*tail]);
                    for(int z=0;z<n;z++){
                        int idx=base+z*tail;
                        sum+=op=="Softmax"?expf(a.x[idx]-peak):a.x[idx];
                        if(op=="CumSum")y.x[idx]=sum;
                    }
                    if(op=="Softmax")for(int z=0;z<n;z++)y.x[base+z*tail]=expf(a.x[base+z*tail]-peak)/sum;
                    if(op=="ReduceMean"||op=="ReduceSum")y.x[u*tail+t]=op=="ReduceMean"?sum/n:sum;
                }
            }
        }else{
            bool expand=op=="Expand",where=op=="Where";
            D d=broad(a.d,expand?b.ints():b.d);
            if(where)d=broad(d,get(2).d);
            y=T(d);
            for(int i=0;i<y.size();i++){
                auto c=y.coords(i);
                float x=a.x.at(a.at(c)),z=b.size()&&!expand?b.x.at(b.at(c)):0;
                float &o=y.x[i];
                if(expand)o=x;
                else if(where)o=x?z:get(2).x.at(get(2).at(c));
                else if(op=="Add")o=x+z;
                else if(op=="Sub")o=x-z;
                else if(op=="Mul")o=x*z;
                else if(op=="Div")o=x/z;
                else if(op=="Pow")o=powf(x,z);
                else if(op=="Equal")o=x==z;
                else if(op=="Less")o=x<z;
                else if(op=="LessOrEqual")o=x<=z;
                else if(op=="GreaterOrEqual")o=x>=z;
                else if(op=="Not")o=!x;
                else if(op=="And")o=x&&z;
                else if(op=="Ceil")o=ceilf(x);
                else if(op=="Exp")o=expf(x);
                else if(op=="Neg")o=-x;
                else if(op=="Sqrt")o=sqrtf(x);
                else if(op=="Sigmoid")o=1/(1+expf(-x));
                else if(op=="Softplus")o=max(x,0.f)+log1pf(expf(-fabsf(x)));
                else if(op=="Relu")o=max(x,0.f);
                else if(op=="Erf")o=erff(x);
                else if(op=="Tanh")o=tanhf(x);
                else if(op=="RandomNormalLike")o=noise(rng);
                else if(op=="Cast")o=p["to"]==7?truncf(x):p["to"]==9?float(x!=0):x;
                else if(op=="Clip")o=min(max(x,b.size()?z:-INFINITY),args.size()>2&&args[2]!=""?get(2).x.at(0):INFINITY);
                else throw runtime_error(op);
            }
        }
        if(step>=5475&&step<=5503)cerr<<step<<" "<<dest<<" "<<J(y.d)<<" "<<(y.size()?y.x[0]:0)<<endl;
        if(!all_of(y.x.begin(),y.x.end(),[](float x){return isfinite(x);}))cerr<<"nonfinite "<<step<<" "<<dest<<endl;
        v[dest]=move(y);
        for(auto &k:args)if(--uses[k.get<string>()]==0 && k!="/Unsqueeze_output_0")v.erase(k.get<string>());
        step++;
        }catch(const exception &e){throw runtime_error(to_string(step)+" "+dest+" "+e.what());}
    }
    return {v.at("/Mul_7_output_0"),v.at("/Unsqueeze_output_0")};
}

// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Reference decoder for the pinned, trusted Multi8 GGUF only.
#include <ggml.h>
#include <gguf.h>
#include <cblas.h>
#include <nlohmann/json.hpp>
#include <fstream>
#include <vector>
#include <map>
#include <cmath>
#include <iostream>
using namespace std;
using J=nlohmann::json;
static void check(bool ok){if(!ok) throw runtime_error("invalid Multi8 graph");}
struct Signal {
    int c=0,t=0;
    vector<float> x;
    Signal()=default;
    Signal(int channels,int length):c(channels),t(length) {
        check(c>0 && c<=2048 && t>0 && t<=2067200);
        x.resize(size_t(c)*t);
    }
};
static Signal conv(const Signal &a,ggml_tensor *w,ggml_tensor *bias,const J &attrs,bool up){
    check(w && w->type==GGML_TYPE_F32 && attrs.at("group")==1);
    int k=w->ne[0], in=a.c, out=w->ne[up?1:2];
    int s=attrs.at("strides")[0],p=attrs.at("pads")[0],d=attrs.at("dilations")[0];
    check(w->ne[up?2:1]==in && s>0 && d>0 && attrs.at("pads")[1]==p);
    int t=up ? (a.t-1)*s-2*p+d*(k-1)+1 : (a.t+2*p-d*(k-1)-1)/s+1;
    Signal y(out,t);
    if(bias){
        check(ggml_nelements(bias)==out && bias->type==GGML_TYPE_F32);
        for(int o=0;o<out;o++) fill_n(y.x.data()+o*t,t,((float*)bias->data)[o]);
    }
    const float *weights=(float*)w->data;
    if(up){
        vector<float> col(out*k*a.t);
        cblas_sgemm(CblasRowMajor,CblasTrans,CblasNoTrans,out*k,a.t,in,1,
            weights,out*k,a.x.data(),a.t,0,col.data(),a.t);
        for(int o=0;o<out;o++) for(int j=0;j<k;j++) for(int i=0;i<a.t;i++){
            int pos=i*s-p+j*d;
            if(pos>=0 && pos<t) y.x[o*t+pos]+=col[(o*k+j)*a.t+i];
        }
    }else{
        vector<float> col(in*k*t);
        for(int m=0;m<in*k;m++) for(int i=0;i<t;i++){
            int pos=i*s-p+(m%k)*d;
            if(pos>=0 && pos<a.t) col[m*t+i]=a.x[(m/k)*a.t+pos];
        }
        cblas_sgemm(CblasRowMajor,CblasNoTrans,CblasNoTrans,out,t,in*k,1,
            weights,in*k,col.data(),t,1,y.x.data(),t);
    }
    return y;
}
static Signal decode(ggml_context *ctx,const J &graph,Signal z,Signal voice){
    map<string,Signal> values;
    values["/Mul_7_output_0"]=move(z);
    values["/Unsqueeze_output_0"]=move(voice);
    auto weight=[&](string key){
        return ggml_get_tensor(ctx,graph.at("params").at(key).get<string>().c_str());
    };
    map<string,int> uses;
    for(auto &node:graph.at("nodes")) for(auto &name:node[1]) uses[name.get<string>()]++;
    for(auto &node:graph.at("nodes")){
        string op=node[0], dest=node[2][0];
        auto &args=node[1], &attrs=node[3];
        Signal y;
        if(op=="Constant"){
            y=Signal(1,1);
            auto &v=attrs.at("value");
            y.x[0]=(v.is_array()?v.at(0):v).get<float>();
        }else{
            auto &a=values.at(args[0].get<string>());
            if(op=="Conv"||op=="ConvTranspose")
                y=conv(a,weight(args[1]),args.size()>2?weight(args[2]):nullptr,attrs,op=="ConvTranspose");
            else{
                y=a;
                if(op=="Add"||op=="Div"){
                    auto &b=values.at(args[1].get<string>());
                    check((b.t==1||b.t==a.t)&&(b.c==1||b.c==a.c));
                    for(int i=0;i<a.c*a.t;i++){
                        float v=b.x[(i/a.t%b.c)*b.t+i%b.t];
                        y.x[i]=op=="Add"?a.x[i]+v:a.x[i]/v;
                    }
                }else if(op=="LeakyRelu"){
                    float alpha=attrs.value("alpha",0.01f);
                    for(float &v:y.x) if(v<0) v*=alpha;
                }else if(op=="Tanh"){for(float &v:y.x) v=tanhf(v);}
                else check(op=="Unsqueeze" && dest=="output");
            }
        }
        values[dest]=move(y);
        for(auto &key:args) if(--uses[key.get<string>()]==0) values.erase(key.get<string>());
    }
    return move(values.at("output"));
}
int main(int argc,char **argv){
    check(argc==4);
    ggml_context *ctx=nullptr;
    auto *file=gguf_init_from_file(argv[1],{false,&ctx});
    check(file && ctx);
    auto id=gguf_find_key(file,"piper.graph");
    check(id>=0);
    int frames=stoi(argv[2]);
    check(frames>0 && frames<=7751);
    Signal z(192,frames),v(512,1);
    ifstream in(argv[3],ios::binary);
    for(auto *a:{&z,&v}) check(bool(in.read((char*)a->x.data(),a->x.size()*4)));
    Signal pcm=decode(ctx,J::parse(gguf_get_val_str(file,id)),move(z),move(v));
    check(pcm.x.size()==size_t(frames)*256);
    check(bool(cout.write((char*)pcm.x.data(),pcm.x.size()*4)));
    gguf_free(file);
    ggml_free(ctx);
}

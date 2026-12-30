// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.ByteArrayOutputStream

// Word 97–2003, main story. Read only the compound streams required by the piece table.
internal fun readerDoc(bytes: ByteArray): String {
    fun ByteArray.num(i:Int)=ByteBuffer.wrap(this,i,4).order(ByteOrder.LITTLE_ENDIAN).int
    fun ByteArray.shortAt(i:Int)=num(i) and 65535
    require(bytes.num(0)==0xe011cfd0.toInt() && bytes.num(4)==0xe11ab1a1.toInt()) { "Wymagany dokument Word 97–2003" }
    val size=1 shl bytes.shortAt(30)
    require(size==512 || size==4096)
    val count=bytes.size/size-1
    fun pos(id:Int):Int { require(id in 0 until count); return (id+1)*size }
    val fatIds=MutableList(109){bytes.num(76+4*it)}
    var next=bytes.num(68)
    val visited=mutableSetOf<Int>()
    while(next>=0){
        require(visited.add(next) && fatIds.size<=count+109)
        val offset=pos(next)
        repeat(size/4-1){fatIds.add(bytes.num(offset+4*it))}
        next=bytes.num(offset+size-4)
    }
    fun chain(id:Int, limit:Int, mini:ByteArray?=null, links:ByteArray?=null):ByteArray {
        require(limit in 0..bytes.size)
        val out=ByteArrayOutputStream()
        var cur=id
        val seen=mutableSetOf<Int>()
        while(cur>=0 && out.size()<limit){
            require(seen.add(cur))
            if(mini==null){
                out.write(bytes,pos(cur),minOf(size,limit-out.size()))
                cur=bytes.num(pos(fatIds[cur/(size/4)])+(cur%(size/4))*4)
            }else{
                require(cur<mini.size/64)
                out.write(mini,cur*64,minOf(64,limit-out.size()))
                cur=checkNotNull(links).num(cur*4)
            }
        }
        return out.toByteArray()
    }
    val dir=chain(bytes.num(48),minOf(bytes.size,2097152))
    fun entry(name:String):Int=(0 until dir.size step 128).first { off ->
        val n=dir.shortAt(off+64)
        n in 2..64 && String(dir,off,n-2,Charsets.UTF_16LE)==name
    }
    fun stream(name:String):ByteArray {
        val i=entry(name)
        val n=dir.num(i+120)
        val start=dir.num(i+116)
        if(n>=4096)return chain(start,n)
        return chain(start,n,chain(dir.num(116),dir.num(120)),chain(bytes.num(60),bytes.size))
    }
    val doc=stream("WordDocument")
    val flags=doc.shortAt(10)
    require(flags and 256==0) { "Dokument jest zaszyfrowany" }
    val table=stream(if(flags and 512==0)"0Table" else "1Table")
    val chars=doc.num(76)
    require(chars in 1..400000)
    var p=doc.num(418)
    while(table[p].toInt()==1)p+=3+table.shortAt(p+1)
    require(table[p].toInt()==2)
    val pieces=(table.num(p+1)-4)/12
    require(pieces in 1..400000)
    p+=5
    return buildString {
        for(i in 0 until pieces){
            val cp=table.num(p+i*4)
            if(cp>=chars)break
            val n=minOf(chars,table.num(p+4+i*4))-cp
            require(cp==length && n in 0..chars-length)
            val fc=table.num(p+4*(pieces+1)+8*i+2)
            if(fc and 0x40000000!=0)append(String(doc,(fc and 0x3fffffff)/2,n,charset("windows-1250")))
            else append(String(doc,fc,n*2,Charsets.UTF_16LE))
        }
        require(length==chars)
    }.replace('\r','\n').replace(Regex("""[\x00-\x08\x0b-\x1f]""")," ").trim()
}

internal fun readerRtf(raw:String):String {
    require(raw.startsWith("{\\rtf"))
    data class State(var skip:Boolean=false,var uc:Int=1,var encoding:String="windows-1252")
    val stack=java.util.ArrayDeque<State>()
    var s=State()
    var i=0
    var fallback=0
    return buildString {
        fun emit(ch:Char){
            if(fallback>0)fallback-- else if(!s.skip)append(ch)
        }
        while(i<raw.length){
            require(length<=400000 && stack.size<256)
            when(val ch=raw[i++]){
                '{'->{stack.push(s);s=s.copy()}
                '}'->s=stack.pop()
                '\r','\n'->Unit
                '\\'->{
                    val c=raw[i++]
                    when(c){
                        '*'->s.skip=true
                        '\\','{','}'->emit(c)
                        '~'->emit(' ')
                        '\''->{emit(String(byteArrayOf(raw.substring(i,i+2).toInt(16).toByte()),charset(s.encoding))[0]);i+=2}
                        in 'a'..'z',in 'A'..'Z'->{
                            val start=i-1
                            while(i<raw.length && raw[i].isLetter())i++
                            val word=raw.substring(start,i)
                            val sign=i
                            if(raw.getOrNull(i)=='-')i++
                            while(i<raw.length && raw[i].isDigit())i++
                            val value=raw.substring(sign,i).toIntOrNull() ?: 0
                            if(raw.getOrNull(i)==' ')i++
                            when(word){
                                "fonttbl","colortbl","stylesheet","info","pict","object","header","footer","fldinst","datastore"->s.skip=true
                                "ansicpg"->if(value in 1250..1258)s.encoding="windows-$value"
                                "bin"->{require(value in 0..raw.length-i);i+=value}
                                "uc"->s.uc=value.coerceIn(0,16)
                                "u"->{if(!s.skip)append(value.toChar());fallback=s.uc}
                                "par","line","page"->emit('\n')
                                "tab"->emit('\t')
                                "emdash","endash"->emit('–')
                            }
                        }
                    }
                }
                else->emit(if(ch.code>=128)String(byteArrayOf(ch.code.toByte()),charset(s.encoding))[0] else ch)
            }
        }
        require(stack.isEmpty())
    }.trim()
}

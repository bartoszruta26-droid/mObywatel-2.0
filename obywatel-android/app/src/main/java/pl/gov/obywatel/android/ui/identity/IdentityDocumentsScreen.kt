// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.identity

import android.content.Context
import android.content.Intent
import android.print.PrintManager
import android.print.PrintDocumentAdapter
import android.print.PrintAttributes
import android.print.PrintDocumentInfo
import android.print.PageRange
import android.os.CancellationSignal
import android.os.Bundle
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

private data class Org(val id:String,val name:String,val type:String,val registry:String)
private data class BrandAsset(val id:String,val orgId:String,val name:String,val category:String,val file:String,val mime:String,val rights:String,val version:Int=1,val createdAt:Long=System.currentTimeMillis())

private fun centralAssetKind(category: String): String = when (category) {
    "Wzór podpisu" -> "Wzór podpisu odręcznego"
    "Hologram / zabezpieczenie" -> "Grafika hologramu / zabezpieczenia"
    "Tło / papier firmowy" -> "Tło dokumentu"
    "Inne" -> "Załącznik"
    else -> category
}
private fun identityAssetCategory(kind: String): String = when (kind) {
    "Wzór podpisu odręcznego" -> "Wzór podpisu"
    "Grafika hologramu / zabezpieczenia" -> "Hologram / zabezpieczenie"
    "Tło dokumentu" -> "Tło / papier firmowy"
    "Załącznik", "Załącznik tekstowy", "Certyfikat", "Ikona", "Ikona wektorowa" -> "Inne"
    else -> kind
}

private object IdentityStore {
    private const val PREF="owd_identity_v1"
    fun orgs(c:Context):List<Org> = runCatching {
        val a=JSONArray(c.getSharedPreferences(PREF,0).getString("orgs","[]"))
        (0 until a.length()).map { val o=a.getJSONObject(it); Org(o.getString("id"),o.getString("name"),o.getString("type"),o.optString("registry")) }
    }.getOrDefault(emptyList())
    fun assets(c:Context):List<BrandAsset> {
        val legacy = runCatching {
            val a=JSONArray(c.getSharedPreferences(PREF,0).getString("assets","[]"))
            (0 until a.length()).map { val o=a.getJSONObject(it); BrandAsset(o.getString("id"),o.getString("org"),o.getString("name"),o.getString("category"),o.getString("file"),o.getString("mime"),o.optString("rights"),o.optInt("version",1),o.optLong("createdAt",0L)) }
        }.getOrDefault(emptyList())
        legacy.forEach { old ->
            runCatching {
                if (pl.gov.obywatel.android.DocumentBrandStore.list(c).none { it.id == old.id }) {
                    val source = File(File(c.filesDir,"owd-brand-assets"), old.file)
                    if (source.isFile) pl.gov.obywatel.android.DocumentBrandStore.importBytes(
                        c, old.orgId, centralAssetKind(old.category), old.name, source.readBytes(),
                        old.rights, old.version, old.createdAt, old.mime, old.id
                    )
                }
            }
        }
        val orgIds = orgs(c).map { it.id }.toSet()
        return pl.gov.obywatel.android.DocumentBrandStore.list(c)
            .filter { it.owner in orgIds }
            .map { asset ->
                BrandAsset(asset.id, asset.owner, asset.label, identityAssetCategory(asset.kind), asset.file,
                    asset.mimeType.ifBlank { when {
                        asset.file.endsWith(".svg.enc") -> "image/svg+xml"
                        asset.file.endsWith(".pdf.enc") -> "application/pdf"
                        else -> "application/octet-stream"
                    } }, asset.rights, asset.version, asset.createdAt)
            }
    }
    fun saveOrgs(c:Context,items:List<Org>) {
        val a=JSONArray(); items.forEach { a.put(JSONObject().put("id",it.id).put("name",it.name).put("type",it.type).put("registry",it.registry)) }
        check(c.getSharedPreferences(PREF,0).edit().putString("orgs",a.toString()).commit())
    }
    fun saveAssets(c:Context,items:List<BrandAsset>) = Unit
    fun file(c:Context,a:BrandAsset)=File(File(c.filesDir,"owd-brand-assets"),a.file)

    fun exportArchive(c: Context): String {
        val prefs = c.getSharedPreferences(PREF, 0)
        // Trigger one-time migration of legacy organization assets to the central catalog.
        assets(c)
        return JSONObject().put("version", 1)
            .put("orgs", prefs.getString("orgs", "[]"))
            // Binary asset data and assignments are carried once by brandAssetArchive.
            .put("assets", JSONArray())
            .put("signatures", c.getSharedPreferences("owd_identity_signatures", 0).getString("records", "[]"))
            .put("templates", c.getSharedPreferences("owd_document_templates", 0).getString("templates", "[]"))
            .toString()
    }

    fun importArchive(c: Context, raw: String) {
        val root = JSONObject(raw)
        require(root.optInt("version") == 1) { "Nieobsługiwana wersja dokumentów identyfikacji." }
        val orgsRaw = root.optString("orgs", "[]")
        val orgArray = JSONArray(orgsRaw)
        val restoredOrgs = (0 until orgArray.length()).map { i ->
            val item = orgArray.getJSONObject(i)
            Org(item.getString("id"), item.getString("name"), item.getString("type"), item.optString("registry"))
        }
        val assetArray = root.optJSONArray("assets") ?: JSONArray()
        assetArray.let { array ->
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val id = item.getString("id")
                val bytes = java.util.Base64.getDecoder().decode(item.getString("bytes"))
                val mime = item.getString("mime")
                require(mime in listOf("image/png", "image/jpeg", "image/webp", "image/svg+xml", "application/pdf")) {
                    "Nieobsługiwany typ zasobu identyfikacji."
                }
                pl.gov.obywatel.android.DocumentBrandStore.importBytes(
                    c, item.getString("orgId"), centralAssetKind(item.getString("category")),
                    item.getString("name"), bytes, item.optString("rights"), item.optInt("version", 1),
                    item.optLong("createdAt", System.currentTimeMillis()), mime, id
                )
            }
        }
        val mergedOrgs = (orgs(c).associateBy { it.id } + restoredOrgs.associateBy { it.id }).values.toList()
        saveOrgs(c, mergedOrgs)

        fun mergeJsonArrays(existingRaw: String?, importedRaw: String, identity: (JSONObject) -> String): String {
            val merged = linkedMapOf<String, JSONObject>()
            val existing = JSONArray(existingRaw ?: "[]")
            for (i in 0 until existing.length()) {
                val item = existing.getJSONObject(i)
                merged[identity(item)] = item
            }
            val imported = JSONArray(importedRaw)
            for (i in 0 until imported.length()) {
                val item = imported.getJSONObject(i)
                val key = identity(item)
                if (!merged.containsKey(key)) merged[key] = item
            }
            val result = JSONArray()
            merged.values.forEach { result.put(it) }
            return result.toString()
        }

        val signaturePrefs = c.getSharedPreferences("owd_identity_signatures", 0)
        val signatures = mergeJsonArrays(signaturePrefs.getString("records", "[]"),
            root.optString("signatures", "[]")) { it.optString("sha256") + ":" + it.optLong("importedAt") }
        check(signaturePrefs.edit().putString("records", signatures).commit())

        val templatePrefs = c.getSharedPreferences("owd_document_templates", 0)
        val templates = mergeJsonArrays(templatePrefs.getString("templates", "[]"),
            root.optString("templates", "[]")) { it.optString("name") + ":" + it.optLong("savedAt") }
        check(templatePrefs.edit().putString("templates", templates).commit())
    }
}

internal fun exportIdentityDocumentsArchive(context: Context): String = IdentityStore.exportArchive(context)
internal fun importIdentityDocumentsArchive(context: Context, raw: String) = IdentityStore.importArchive(context, raw)

private val kinds=listOf("Fundacja","Stowarzyszenie","Podmiot kościelny","Jednostka organizacyjna","Przedsiębiorstwo / spółka","Podmiot rodowy","Działalność osoby fizycznej","Inny")
private val categories=listOf("Logo","Herb","Godło","Flaga","Pieczęć","Wzór podpisu","Hologram / zabezpieczenie","Znak wodny","Tło / papier firmowy","Inne")

@Composable
fun IdentityDocumentsScreen(onBack:()->Unit) {
    val c= LocalContext.current
    val scope= rememberCoroutineScope()
    val orgs= remember { mutableStateListOf<Org>().apply { addAll(IdentityStore.orgs(c)) } }
    val assets= remember { mutableStateListOf<BrandAsset>().apply { addAll(IdentityStore.assets(c)) } }
    var page by remember { mutableStateOf("Dokumenty") }
    var orgId by remember { mutableStateOf(orgs.firstOrNull()?.id.orEmpty()) }
    var orgName by remember { mutableStateOf("") }
    var orgType by remember { mutableStateOf(kinds.first()) }
    var registry by remember { mutableStateOf("") }
    var assetName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.first()) }
    var rights by remember { mutableStateOf("") }
    var templateName by remember { mutableStateOf("Dokument") }
    val documentGroups = listOf("Ogólne")
    var documentGroup by remember { mutableStateOf("Ogólne") }
    var layout by remember { mutableStateOf(DocumentLayout()) }
    var title by remember { mutableStateOf("Zaświadczenie") }
    var number by remember { mutableStateOf("OWD/2026/0001") }
    var recipient by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("Treść dokumentu…") }
    var signer by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Osoba uprawniona") }
    var watermark by remember { mutableStateOf("WZÓR") }
    var logoId by remember { mutableStateOf("") }
    var sealId by remember { mutableStateOf("") }
    var signatureId by remember { mutableStateOf("") }
    var backgroundId by remember { mutableStateOf("") }
    var flagId by remember { mutableStateOf("") }
    var emblemId by remember { mutableStateOf("") }
    var securityId by remember { mutableStateOf("") }
    var lastPdf by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("") }

    val assetPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            runCatching {
                val asset=withContext(Dispatchers.IO) {
                    val mime=c.contentResolver.getType(uri) ?: "application/octet-stream"
                    require(mime in listOf("image/png","image/jpeg","image/webp","image/svg+xml","application/pdf")) { "Dozwolone: PNG, SVG, JPG, WEBP, PDF." }
                    val bytes=c.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Nie można odczytać pliku.")
                    require(bytes.isNotEmpty() && bytes.size<=20*1024*1024) { "Plik pusty lub większy niż 20 MB." }
                    require(rights.isNotBlank()) { "Podaj podstawę prawa do używania zasobu (np. własność, licencja, zgoda)." }
                    val id=UUID.randomUUID().toString()
                    val finalName=assetName.ifBlank{"Zasób "+(assets.size+1)}
                    val version=assets.filter{it.orgId==orgId&&it.name.equals(finalName,true)}.maxOfOrNull{it.version}?.plus(1) ?: 1
                    val stored=pl.gov.obywatel.android.DocumentBrandStore.importBytes(
                        c, orgId, centralAssetKind(category), finalName, bytes, rights, version,
                        System.currentTimeMillis(), mime, id
                    )
                    BrandAsset(stored.id,orgId,finalName,category,stored.file,mime,rights,version,stored.createdAt)
                }
                IdentityStore.saveAssets(c,assets.toList()+asset); assets.add(0,asset)
                assetName=""; rights=""; message="Zasób dodany do biblioteki podmiotu."
            }.onFailure { message=it.message ?: "Błąd importu zasobu." }
        }
    }
    val pdfSaver=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if(uri!=null) scope.launch {
            runCatching {
                val bytes=withContext(Dispatchers.IO) {
                    renderPdf(c,title,number,recipient,body,signer,role,watermark,
                        orgs.firstOrNull{it.id==orgId},
                        assets.firstOrNull{it.id==logoId},assets.firstOrNull{it.id==sealId},assets.firstOrNull{it.id==signatureId},
                        assets.firstOrNull{it.id==backgroundId},assets.firstOrNull{it.id==flagId},assets.firstOrNull{it.id==emblemId},assets.firstOrNull{it.id==securityId},documentGroup,layout)
                }
                withContext(Dispatchers.IO) { c.contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)} ?: error("Nie można zapisać PDF.") }
                lastPdf=uri; message="PDF zapisany. Wzór podpisu i grafika pieczęci nie są podpisem elektronicznym."
            }.onFailure { message=it.message ?: "Błąd eksportu PDF." }
        } else message="Anulowano zapis PDF."
    }
    val signedImporter=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            runCatching {
                val meta=withContext(Dispatchers.IO) {
                    val bytes=c.contentResolver.openInputStream(uri)?.use{it.readBytes()} ?: error("Nie można odczytać PDF.")
                    require(bytes.size>5 && String(bytes.copyOfRange(0,5),Charsets.US_ASCII)=="%PDF-") {"Niepoprawny PDF."}
                    val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
                    JSONObject().put("sha256",hash).put("importedAt",System.currentTimeMillis())
                        .put("verification","NOT_VERIFIED").put("note","Import pliku po podpisaniu; certyfikat i podpis niezweryfikowane.")
                }
                val p=c.getSharedPreferences("owd_identity_signatures",0)
                val a=JSONArray(p.getString("records","[]")).put(meta)
                check(p.edit().putString("records",a.toString()).commit())
                message="Zapisano SHA-256 i czas importu. Podpis pozostaje NIEZWERYFIKOWANY."
            }.onFailure { message=it.message ?: "Błąd importu podpisanego PDF." }
        }
    }

    Surface(Modifier.fillMaxSize().semantics{paneTitle="Zarządzanie dokumentami i identyfikacją"},color=MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(16.dp).then(if (page == "Dokumenty") Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,contentDescription="Wróć")}
                Column(Modifier.weight(1f)){Text("Zarządzanie",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.semantics{heading()});Text("Dokumenty i identyfikacja wizualna",style=MaterialTheme.typography.bodySmall)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("Dokumenty","Biblioteka","Podmioty","Podpisy").forEach { FilterChip(selected=page==it,onClick={page=it},label={Text(it)}) }
            }
            Spacer(Modifier.height(8.dp))
            when(page) {
                "Podmioty" -> {
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Dodawanie podmiotu") {
                    OutlinedTextField(orgName,{orgName=it},label={Text("Nazwa podmiotu")},modifier=Modifier.fillMaxWidth())
                    SimpleChoice("Rodzaj podmiotu",orgType,kinds){orgType=it}
                    OutlinedTextField(registry,{registry=it},label={Text("KRS / NIP / REGON / identyfikator")},modifier=Modifier.fillMaxWidth())
                    Button(onClick={
                        if(orgName.isNotBlank()){
                            val o=Org(UUID.randomUUID().toString(),orgName.trim(),orgType,registry.trim())
                            orgs.add(o);IdentityStore.saveOrgs(c,orgs.toList());orgId=o.id;orgName="";registry=""
                            message="Podmiot dodany."
                        }
                    },modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Text(" Dodaj podmiot")}
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(8.dp)){
                        items(orgs,key={it.id}){o->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(o.name,fontWeight=FontWeight.Bold);Text(o.type+" • "+o.registry,style=MaterialTheme.typography.bodySmall);TextButton(onClick={orgId=o.id;page="Biblioteka"}){Text("Biblioteka tego podmiotu")}}}}
                    }
                }
                "Biblioteka" -> {
                    OrgChoice(orgs,orgId){orgId=it}
                    Text("Logotypy, herby, godła, flagi, pieczęcie, podpisy, zabezpieczenia i tła.",style=MaterialTheme.typography.bodySmall)
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Dodawanie zasobu") {
                    OutlinedTextField(assetName,{assetName=it},label={Text("Nazwa zasobu")},modifier=Modifier.fillMaxWidth())
                    SimpleChoice("Kategoria",category,categories){category=it}
                    OutlinedTextField(rights,{rights=it},label={Text("Prawa / podstawa użycia")},modifier=Modifier.fillMaxWidth())
                    Button(onClick={assetPicker.launch(arrayOf("image/png","image/jpeg","image/webp","image/svg+xml","application/pdf"))},enabled=orgId.isNotBlank(),modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Text(" Wgraj zasób")}
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(6.dp)){
                        items(assets.filter{it.orgId==orgId},key={it.id}){a->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){Text(a.name,fontWeight=FontWeight.SemiBold);Text(a.category+" • "+a.mime+" • wersja "+a.version,style=MaterialTheme.typography.bodySmall)
                        Text("Dodano: "+java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.getDefault()).format(java.util.Date(a.createdAt)),style=MaterialTheme.typography.labelSmall);if(a.rights.isNotBlank())Text("Prawa: "+a.rights,style=MaterialTheme.typography.labelSmall)}}}
                    }
                    Text("PNG/JPG/WEBP są osadzane w PDF; SVG i PDF są archiwizowane w bibliotece, ale nie są jeszcze rasteryzowane w eksporcie.",style=MaterialTheme.typography.labelSmall)
                }
                "Dokumenty" -> {
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Podmiot i dane dokumentu") {
                    OrgChoice(orgs,orgId){orgId=it}
                    SimpleChoice("Grupa dokumentu",documentGroup,documentGroups){ documentGroup=it }
                    OutlinedButton(onClick={
                        templateName = "Dokument"
                        role = "Osoba uprawniona"
                        watermark = "WZÓR"
                        layout = DocumentLayout()
                        message = "Zastosowano wspólny układ dokumentu A4. Rodzaj dokumentu określają treść, pola i dane wystawcy."
                    },modifier=Modifier.fillMaxWidth()){ Text("Przywróć wspólny układ") }
                    OutlinedTextField(templateName,{templateName=it},label={Text("Nazwa szablonu")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(title,{title=it},label={Text("Tytuł dokumentu")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(number,{number=it},label={Text("Numer dokumentu / rejestru")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(recipient,{recipient=it},label={Text("Adresat / przedmiot")},modifier=Modifier.fillMaxWidth(),minLines=2)
                    OutlinedTextField(body,{body=it},label={Text("Treść")},modifier=Modifier.fillMaxWidth(),minLines=4)
                    OutlinedTextField(signer,{signer=it},label={Text("Osoba podpisująca")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(role,{role=it},label={Text("Stanowisko / funkcja / tytuł")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(watermark,{watermark=it},label={Text("Znak wodny")},modifier=Modifier.fillMaxWidth())
                    }
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Projektant układu dokumentu") { DocumentLayoutEditor(layout) { layout = it } }
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Zasoby graficzne dokumentu") {
                    AssetChoice("Logo",assets.filter{it.orgId==orgId&&it.category=="Logo"},logoId){logoId=it}
                    AssetChoice("Pieczęć",assets.filter{it.orgId==orgId&&it.category=="Pieczęć"},sealId){sealId=it}
                    AssetChoice("Wzór podpisu",assets.filter{it.orgId==orgId&&it.category=="Wzór podpisu"},signatureId){signatureId=it}
                    AssetChoice("Tło / papier firmowy",assets.filter{it.orgId==orgId&&it.category=="Tło / papier firmowy"},backgroundId){backgroundId=it}
                    AssetChoice("Flaga",assets.filter{it.orgId==orgId&&it.category=="Flaga"},flagId){flagId=it}
                    AssetChoice("Herb / godło",assets.filter{it.orgId==orgId&&(it.category=="Herb"||it.category=="Godło")},emblemId){emblemId=it}
                    AssetChoice("Hologram / zabezpieczenie",assets.filter{it.orgId==orgId&&(it.category=="Hologram / zabezpieczenie"||it.category=="Znak wodny")},securityId){securityId=it}
                    }
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Zapisywanie i wczytywanie szablonów") {
                    OutlinedButton(onClick={
                        runCatching {
                            val prefs=c.getSharedPreferences("owd_document_templates",0)
                            val all=JSONArray(prefs.getString("templates","[]"))
                            all.put(JSONObject().put("name",templateName).put("group",documentGroup).put("orgId",orgId).put("title",title).put("number",number)
                                .put("recipient",recipient).put("body",body).put("signer",signer).put("role",role).put("watermark",watermark)
                                .put("logoId",logoId).put("sealId",sealId).put("signatureId",signatureId)
                                .put("backgroundId",backgroundId).put("flagId",flagId).put("emblemId",emblemId).put("securityId",securityId)
                                .put("layout",layout.toJson()).put("savedAt",System.currentTimeMillis()))
                            check(prefs.edit().putString("templates",all.toString()).commit())
                            message="Zapisano szablon: "+templateName
                        }.onFailure{message=it.message ?: "Nie udało się zapisać szablonu."}
                    },modifier=Modifier.fillMaxWidth()){Text("Zapisz szablon")}
                    OutlinedButton(onClick={
                        runCatching {
                            val all=JSONArray(c.getSharedPreferences("owd_document_templates",0).getString("templates","[]"))
                            require(all.length()>0){"Brak zapisanych szablonów."}
                            val t=all.getJSONObject(all.length()-1)
                            templateName=t.optString("name","Mój szablon");documentGroup=t.optString("group","Ogólne");orgId=t.optString("orgId",orgId)
                            title=t.optString("title",title);number=t.optString("number",number);recipient=t.optString("recipient",recipient)
                            body=t.optString("body",body);signer=t.optString("signer",signer);role=t.optString("role",role)
                            watermark=t.optString("watermark",watermark);logoId=t.optString("logoId","");sealId=t.optString("sealId","")
                            signatureId=t.optString("signatureId","");backgroundId=t.optString("backgroundId","")
                            flagId=t.optString("flagId","");emblemId=t.optString("emblemId","");securityId=t.optString("securityId","");layout=DocumentLayout.fromJson(t.optJSONObject("layout"))
                            message="Wczytano ostatnio zapisany szablon wraz z rozmieszczeniem elementów."
                        }.onFailure{message=it.message ?: "Nie udało się wczytać szablonu."}
                    },modifier=Modifier.fillMaxWidth()){Text("Wczytaj ostatni szablon")}
                    }
                    pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Eksport, podpisywanie i drukowanie") {
                    Button(onClick={pdfSaver.launch(number.replace('/','-')+".pdf")},enabled=orgId.isNotBlank(),modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.PictureAsPdf,null);Text(" Eksportuj PDF")}
                    OutlinedButton(onClick={
                        val u=lastPdf
                        if(u==null) message="Najpierw wygeneruj PDF."
                        else {
                            val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,u);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
                            runCatching{c.startActivity(Intent.createChooser(intent,"Przekaż dokument do podpisu"))}
                                .onFailure{message=it.message ?: "Nie można otworzyć aplikacji do podpisu."}
                            message="Przekazanie do wybranej aplikacji. Podpis zostanie złożony poza OWD."
                        }
                    },modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Draw,null);Text(" Przekaż PDF do podpisu")}
                    OutlinedButton(onClick={
                        val u=lastPdf
                        if(u==null) message="Najpierw wygeneruj PDF."
                        else runCatching {
                            val bytes=c.contentResolver.openInputStream(u)?.use{it.readBytes()} ?: error("Nie można odczytać PDF.")
                            val manager=c.getSystemService(Context.PRINT_SERVICE) as PrintManager
                            manager.print(title,PdfBytesPrintAdapter(title,bytes),PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setColorMode(PrintAttributes.COLOR_MODE_COLOR).build())
                            message="Przekazano dokument do systemowej usługi drukowania."
                        }.onFailure{message=it.message ?: "Nie udało się uruchomić drukowania."}
                    },modifier=Modifier.fillMaxWidth()){Text("Drukuj PDF")}
                    }
                }
                else -> {
                    Text("Walidacja podpisów PAdES",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                    Text("Obecna wersja rejestruje skrót SHA-256 i czas importu, ale nie potwierdza poprawności kryptograficznej podpisu. Wynik NIEZWERYFIKOWANY nie może być traktowany jako podpis ważny. Pełna walidacja wymaga silnika zgodnego z ETSI EN 319 102-1 / EN 319 142-1, walidacji ścieżki certyfikacji, statusu unieważnienia OCSP/CRL, znaczników czasu oraz unijnego wykazu zaufanych list (w tym formatu TLv6).",style=MaterialTheme.typography.bodySmall)
                    Text("Importuj dokument PDF po podpisaniu",style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold)
                    Button(onClick={signedImporter.launch(arrayOf("application/pdf"))},modifier=Modifier.fillMaxWidth()){Text("Importuj podpisany PDF")}
                }
            }
            if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=8.dp))
        }
    }
}

@Composable
private fun DocumentLayoutEditor(layout: DocumentLayout, onChange: (DocumentLayout) -> Unit) {
    var currentPage by remember { mutableIntStateOf(1) }
    var selectedKey by remember { mutableStateOf("title:1") }
    val pageElements = layout.elements.filter { it.page == currentPage }
    val selected = layout.elements.firstOrNull { it.id + ":" + it.page == selectedKey } ?: pageElements.firstOrNull() ?: layout.elements.first()
        ?: pageElements.firstOrNull()
        ?: layout.elements.first()
    LaunchedEffect(selected.id, selected.page) { selectedKey = "${selected.id}:${selected.page}" }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Projektant układu dokumentu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Górne 30 punktów strony jest zarezerwowane na stałą informację o pochodzeniu dokumentu.", style = MaterialTheme.typography.bodySmall)
        Text("Przeciągnij ramkę na podglądzie strony A4. Współrzędne i rozmiary są wyrażone w punktach PDF.", style = MaterialTheme.typography.bodySmall)
        SimpleChoice("Edytowana strona", currentPage.toString(), (1..layout.pageCount).map { it.toString() }) {
            currentPage = it.toInt()
            selectedKey = pageElements.firstOrNull()?.let { it.id + ":" + it.page } ?: "body:1"
        }
        DocumentLayoutCanvas(layout, currentPage, selectedKey, onSelect = { selectedKey = "${it.id}:${it.page}" }) { moved ->
            onChange(layout.update(moved))
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Dodawanie elementów dekoracyjnych") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                val item = DocumentLayoutElement(UUID.randomUUID().toString(), "Linia", 42f, 620f, 250f, 2f, 2f, page=currentPage, kind="line")
                onChange(layout.copy(elements=layout.elements + item)); selectedKey="${item.id}:${item.page}"
            }, modifier=Modifier.weight(1f)) { Text("Linia") }
            OutlinedButton(onClick = {
                val item = DocumentLayoutElement(UUID.randomUUID().toString(), "Ramka", 42f, 620f, 250f, 100f, 1.5f, page=currentPage, kind="frame")
                onChange(layout.copy(elements=layout.elements + item)); selectedKey="${item.id}:${item.page}"
            }, modifier=Modifier.weight(1f)) { Text("Ramka") }
            OutlinedButton(onClick = {
                val item = DocumentLayoutElement(UUID.randomUUID().toString(), "Ornament", 250f, 620f, 60f, 40f, 24f, page=currentPage, kind="ornament")
                onChange(layout.copy(elements=layout.elements + item)); selectedKey="${item.id}:${item.page}"
            }, modifier=Modifier.weight(1f)) { Text("Ornament") }
        }
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Właściwości elementu") {
        Text("Elementy na stronie: ${pageElements.size}", style = MaterialTheme.typography.labelSmall)
        SimpleChoice(
            "Edytowany element",
            selected.label + " • str. " + selected.page,
            layout.elements.map { it.label + " • str. " + it.page }
        ) { label ->
            layout.elements.firstOrNull { it.label + " • str. " + it.page == label }?.let {
                selectedKey = "${it.id}:${it.page}"

            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(selected.x.toInt().toString(), { v -> if (!selected.locked) v.toFloatOrNull()?.let { onChange(layout.update(selected.copy(x=it.coerceIn(0f,595f)))) } }, label={Text("X")}, enabled=!selected.locked, modifier=Modifier.weight(1f))
            OutlinedTextField(selected.y.toInt().toString(), { v -> if (!selected.locked) v.toFloatOrNull()?.let { onChange(layout.update(selected.copy(y=it.coerceIn(0f,842f)))) } }, label={Text("Y")}, enabled=!selected.locked, modifier=Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(selected.width.toInt().toString(), { v -> if (!selected.locked) v.toFloatOrNull()?.let { onChange(layout.update(selected.copy(width=it.coerceIn(1f,595f)))) } }, label={Text("Szerokość")}, enabled=!selected.locked, modifier=Modifier.weight(1f))
            OutlinedTextField(selected.height.toInt().toString(), { v -> if (!selected.locked) v.toFloatOrNull()?.let { onChange(layout.update(selected.copy(height=it.coerceIn(1f,842f)))) } }, label={Text("Wysokość")}, enabled=!selected.locked, modifier=Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Widoczny")
            Spacer(Modifier.width(8.dp))
            Switch(checked=selected.visible, onCheckedChange={onChange(layout.update(selected.copy(visible=it)))})
            Spacer(Modifier.width(16.dp))
            Text("Zablokowany")
            Spacer(Modifier.width(8.dp))
            Switch(checked=selected.locked, onCheckedChange={onChange(layout.update(selected.copy(locked=it)))})
        }
        OutlinedTextField(selected.fontSize.toInt().toString(), { v -> if (!selected.locked) v.toFloatOrNull()?.let { onChange(layout.update(selected.copy(fontSize=it.coerceIn(5f,72f)))) } }, label={Text("Rozmiar tekstu")}, enabled=!selected.locked, modifier=Modifier.fillMaxWidth())
        OutlinedButton(
            onClick = {
                val base = layout.elements.firstOrNull { it.id == selected.id && it.page == 1 } ?: selected
                val clone = base.copy(page=currentPage, x=42f, y=if (base.id=="body") 350f else base.y)
                if (layout.elements.none { it.id == clone.id && it.page == currentPage }) {
                    onChange(layout.copy(elements=layout.elements + clone))
                    selectedKey = "${clone.id}:${clone.page}"
                }
            },
            enabled = layout.elements.none { it.id == selected.id && it.page == currentPage } && selected.page != currentPage,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Dodaj kopię elementu na tej stronie") }
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Zarządzanie stronami i układem") {
        OutlinedButton(
            onClick = { onChange(layout.copy(pageCount=(layout.pageCount+1).coerceAtMost(100))); currentPage=(layout.pageCount+1).coerceAtMost(100) },
            enabled = layout.pageCount < 100,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Dodaj stronę") }
        OutlinedButton(onClick={onChange(DocumentLayout.forGroup("Ogólne"));currentPage=1;selectedKey="title:1"}, modifier=Modifier.fillMaxWidth()) { Text("Przywróć układ domyślny") }
        }
    }
}

@Composable
private fun DocumentLayoutCanvas(
    layout: DocumentLayout,
    page: Int,
    selectedKey: String,
    onSelect: (DocumentLayoutElement) -> Unit,
    onMove: (DocumentLayoutElement) -> Unit
) {
    val elements = layout.elements.filter { it.page == page && it.visible }
    val currentLayout by rememberUpdatedState(layout)
    val selectCurrent by rememberUpdatedState(onSelect)
    val moveCurrent by rememberUpdatedState(onMove)
    Canvas(
        modifier = Modifier.fillMaxWidth().height(420.dp).pointerInput(page) {
            var dragging: DocumentLayoutElement? = null
            val scale = minOf(size.width / 595f, size.height / 842f)
            val left = (size.width - 595f * scale) / 2f
            val top = (size.height - 842f * scale) / 2f
            detectDragGestures(
                onDragStart = { point ->
                    val x = (point.x - left) / scale
                    val y = (point.y - top) / scale
                    dragging = currentLayout.elements.filter { it.page == page && it.visible }.asReversed().firstOrNull { x >= it.x && x <= it.x+it.width && y >= it.y && y <= it.y+it.height && !it.locked }
                    dragging?.let(selectCurrent)
                },
                onDrag = { change, amount ->
                    val current = dragging ?: return@detectDragGestures
                    change.consume()
                    val updated = current.copy(
                        x = (current.x + amount.x / scale).coerceIn(0f, 595f-current.width),
                        y = (current.y + amount.y / scale).coerceIn(0f, 842f-current.height)
                    )
                    dragging = updated
                    moveCurrent(updated)
                },
                onDragEnd = { dragging = null },
                onDragCancel = { dragging = null }
            )
        }
    ) {
        val scale = minOf(size.width / 595f, size.height / 842f)
        val left = (size.width - 595f * scale) / 2f
        val top = (size.height - 842f * scale) / 2f
        drawRect(ComposeColor(0xFFE6E9ED))
        drawRect(ComposeColor.White, Offset(left,top), Size(595f*scale,842f*scale))
        elements.forEach { element ->
            val chosen = "${element.id}:${element.page}" == selectedKey
            val origin = Offset(left+element.x*scale,top+element.y*scale)
            val rectSize = Size(element.width*scale,element.height*scale)
            drawRect(if(chosen) ComposeColor(0xFFB7D5F5) else ComposeColor(0xFFE8EDF3),origin,rectSize)
            drawRect(if(chosen) ComposeColor(0xFF1558A6) else ComposeColor(0xFF68788A),origin,rectSize,style=androidx.compose.ui.graphics.drawscope.Stroke(width=if(chosen) 2.5f else 1f))
            drawContext.canvas.nativeCanvas.drawText(
                element.label,
                origin.x+4f,
                origin.y+(14f*scale).coerceAtLeast(8f),
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color=android.graphics.Color.DKGRAY
                    textSize=(element.fontSize*scale).coerceIn(7f,16f)
                }
            )
        }
    }
}

@Composable private fun SimpleChoice(label:String,value:String,options:List<String>,onPick:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box { OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text(label+": "+value)};DropdownMenu(open,{open=false}){options.forEach{DropdownMenuItem(text={Text(it)},onClick={onPick(it);open=false})}} }
}
@Composable private fun OrgChoice(items:List<Org>,selected:String,onPick:(String)->Unit){
    SimpleChoice("Podmiot",items.firstOrNull{it.id==selected}?.name ?: "Dodaj podmiot",items.map{it.name}){name->items.firstOrNull{it.name==name}?.let{onPick(it.id)}}
}
@Composable private fun AssetChoice(label:String,items:List<BrandAsset>,selected:String,onPick:(String)->Unit){
    SimpleChoice(label,items.firstOrNull{it.id==selected}?.name ?: "Brak",listOf("Brak")+items.map{it.name}){name->onPick(items.firstOrNull{it.name==name}?.id ?: "")}
}


@Composable
private fun DocumentPdfPreview(
    context: Context, title: String, number: String, recipient: String, body: String,
    signer: String, role: String, watermark: String, org: Org?, logo: BrandAsset?,
    seal: BrandAsset?, signature: BrandAsset?, background: BrandAsset?, flag: BrandAsset?,
    emblem: BrandAsset?, security: BrandAsset?, group: String, layout: DocumentLayout
) {
    var previewPage by remember { mutableIntStateOf(0) }
    val preview by produceState<Pair<android.graphics.Bitmap?,Int>>(null to 0, title, number, recipient, body, signer, role, watermark, org, logo, seal, signature, background, flag, emblem, security, group, layout, previewPage) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = renderPdf(context, title, number, recipient, body, signer, role, watermark,
                    org, logo, seal, signature, background, flag, emblem, security, group, layout)
                val file = File.createTempFile("owd-preview-", ".pdf", context.cacheDir)
                try {
                    file.writeBytes(bytes)
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                        val renderer = PdfRenderer(descriptor)
                        try {
                            val count = renderer.pageCount
                            if (count == 0) null to 0
                            else {
                                val index = previewPage.coerceIn(0,count-1)
                                renderer.openPage(index).use { page ->
                                    val width = 900
                                    val height = (width.toFloat() * page.height / page.width).toInt()
                                    val rendered = android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888)
                                    page.render(rendered,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    rendered to count
                                }
                            }
                        } finally { renderer.close() }
                    }
                } finally { file.delete() }
            }.getOrElse { null to 0 }
        }
    }
    val bitmap=preview.first
    val pageCount=preview.second
    LaunchedEffect(pageCount) { if(pageCount>0) previewPage=previewPage.coerceIn(0,pageCount-1) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Podgląd dokumentu — render eksportowanego PDF", fontWeight = FontWeight.Bold)
            Text("Każda wyświetlana strona pochodzi z renderowania tego samego PDF, który jest zapisywany podczas eksportu.", style = MaterialTheme.typography.bodySmall)
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = "Podgląd strony ${previewPage+1} z $pageCount",
                    modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween, modifier=Modifier.fillMaxWidth()) {
                    TextButton(onClick={previewPage=(previewPage-1).coerceAtLeast(0)},enabled=previewPage>0){Text("Poprzednia")}
                    Text("Strona ${previewPage+1} z $pageCount",style=MaterialTheme.typography.labelMedium)
                    TextButton(onClick={previewPage=(previewPage+1).coerceAtMost(pageCount-1)},enabled=previewPage<pageCount-1){Text("Następna")}
                }
            } else {
                Text("Nie udało się wyrenderować podglądu PDF.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
private fun renderPdf(c:Context,title:String,number:String,recipient:String,body:String,signer:String,role:String,watermark:String,org:Org?,logo:BrandAsset?,seal:BrandAsset?,signature:BrandAsset?,background:BrandAsset?,flag:BrandAsset?,emblem:BrandAsset?,security:BrandAsset?,group:String,layout:DocumentLayout=DocumentLayout()):ByteArray {
    val pdf=PdfDocument()
    val bodyPages = paginateDocumentBody(body, layout)
    for (pageNumber in bodyPages.indices) {
    val page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,pageNumber+1).create())
    val canvas=page.canvas
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(android.graphics.Color.WHITE)
    background?.let{drawImage(c,canvas,it,0f,0f,595f,842f)}
    val navy=android.graphics.Color.rgb(28,48,76)
    val burgundy=android.graphics.Color.rgb(105,34,54)
    val forest=android.graphics.Color.rgb(37,83,66)
    val slate=android.graphics.Color.rgb(65,76,91)
    val accent=android.graphics.Color.rgb(28,48,76)
    val margin=42f

    // User-created geometry and ornaments are rendered into the actual PDF page.
    layout.elements.filter { it.page == pageNumber + 1 && it.visible && it.kind in setOf("line", "frame", "ornament") }.forEach { e ->
        p.color=accent
        when (e.kind) {
            "line" -> {
                p.style=Paint.Style.STROKE
                p.strokeWidth=e.fontSize.coerceAtLeast(0.5f)
                canvas.drawLine(e.x,e.y,e.x+e.width,e.y+e.height,p)
                p.style=Paint.Style.FILL
            }
            "frame" -> {
                p.style=Paint.Style.STROKE
                p.strokeWidth=e.fontSize.coerceIn(0.5f,12f)
                canvas.drawRect(e.x,e.y,e.x+e.width,e.y+e.height,p)
                p.style=Paint.Style.FILL
            }
            "ornament" -> {
                p.typeface=Typeface.SERIF
                p.textSize=e.fontSize.coerceIn(8f,96f)
                canvas.drawText("❦",e.x,e.y+e.height.coerceAtMost(e.fontSize),p)
                p.typeface=Typeface.DEFAULT
            }
        }
    }
    layout.element("flag",pageNumber+1)?.takeIf { it.visible }?.let { e -> flag?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
    layout.element("emblem",pageNumber+1)?.takeIf { it.visible }?.let { e -> emblem?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
    layout.element("logo",pageNumber+1)?.takeIf { it.visible }?.let { e -> logo?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
    p.color=accent;p.strokeWidth=2.2f
    layout.element("header",pageNumber+1)?.takeIf { it.visible }?.let { e -> canvas.drawLine(e.x,e.y+e.height,e.x+e.width,e.y+e.height,p) }
    p.textSize=8.5f;p.typeface=Typeface.DEFAULT
    p.color=android.graphics.Color.DKGRAY
    canvas.drawText(group.uppercase(java.util.Locale("pl")),margin,132f,p)
    p.textSize=15f;p.typeface=Typeface.DEFAULT_BOLD;p.color=accent
    layout.element("header",pageNumber+1)?.takeIf { it.visible }?.let { e -> p.textSize=e.fontSize; canvas.drawText((org?.name ?: "Podmiot").take(58),e.x,e.y+e.fontSize,p) }
    p.color=android.graphics.Color.LTGRAY;p.textSize=48f;p.typeface=Typeface.DEFAULT_BOLD
    canvas.save();canvas.rotate(-30f,295f,420f);layout.element("watermark",pageNumber+1)?.takeIf { it.visible }?.let { element -> p.textSize=element.fontSize; canvas.drawText(watermark.take(20),element.x,element.y,p) };canvas.restore()
    p.color=accent;p.textSize=21f
    val titleY=layout.element("title",pageNumber+1)?.y ?: 184f
    layout.element("title",pageNumber+1)?.takeIf { it.visible }?.let { element -> p.textSize=element.fontSize; canvas.drawText(title.take(48),element.x,element.y+element.height.coerceAtMost(element.fontSize),p) }
    p.color=android.graphics.Color.DKGRAY;p.textSize=9.5f;p.typeface=Typeface.DEFAULT
    canvas.drawText("Numer: "+number,margin,titleY+24f,p)
    canvas.drawText("Data wystawienia: "+java.text.SimpleDateFormat("dd.MM.yyyy",java.util.Locale("pl")).format(java.util.Date()),margin,titleY+40f,p)
    canvas.drawText("Identyfikator OWD: "+number,margin,titleY+56f,p)
    val recipientLabel="ADRESAT / PRZEDMIOT:"
    layout.element("recipient",pageNumber+1)?.takeIf { it.visible }?.let { element ->
        p.color=accent;p.typeface=Typeface.DEFAULT_BOLD;p.textSize=9f
        canvas.drawText(recipientLabel,element.x,element.y,p)
        p.color=android.graphics.Color.DKGRAY;p.typeface=Typeface.DEFAULT;p.textSize=element.fontSize
        drawLines(canvas,recipient,element.x,element.y+20f,element.width,p)
    }
    val bodyY=layout.element("body",pageNumber+1)?.y ?: titleY+166f
    p.color=android.graphics.Color.DKGRAY;p.textSize=layout.element("body",pageNumber+1)?.fontSize ?: 10f
    layout.element("body",pageNumber+1)?.takeIf { it.visible }?.let { element -> p.textSize=element.fontSize; drawLines(canvas,bodyPages.getOrElse(pageNumber){""},element.x,element.y,element.width,p) }
    // Group-specific reference fields and separators establish a distinct formal hierarchy.
    layout.element("reference",pageNumber+1)?.takeIf { it.visible }?.let { e ->
        p.color=accent;p.strokeWidth=0.8f
        canvas.drawLine(e.x,e.y,e.x+e.width,e.y,p)
        p.textSize=e.fontSize;p.typeface=Typeface.DEFAULT;p.color=android.graphics.Color.DKGRAY
        val referenceLabel="PODSTAWA / INFORMACJE UZUPEŁNIAJĄCE"
        canvas.drawText(referenceLabel,e.x,e.y+16f,p)
        canvas.drawText("………………………………………………………………………………",e.x,e.y+34f,p)
    }
    // Signature area: specimen is visibly distinguished from a cryptographic signature.
    val signatureElement=layout.element("signature",pageNumber+1)
    val signY=signatureElement?.y ?: 675f
    if (signatureElement?.visible != false) {
        val signX=signatureElement?.x ?: margin
        p.color=accent;p.strokeWidth=0.8f
        canvas.drawLine(signX,signY,signX+(signatureElement?.width ?: (595f-margin*2)),signY,p)
        p.color=android.graphics.Color.DKGRAY;p.textSize=signatureElement?.fontSize ?: 9f;p.typeface=Typeface.DEFAULT_BOLD
        canvas.drawText(role.take(65),signX,signY+20f,p)
        p.typeface=Typeface.DEFAULT
        canvas.drawText(signer.take(65),signX,signY+37f,p)
        canvas.drawLine(signX,signY+66f,signX+175f,signY+66f,p)
        canvas.drawText("Podpis osoby uprawnionej",signX,signY+79f,p)
        layout.element("seal",pageNumber+1)?.takeIf { it.visible }?.let { e -> seal?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
        layout.element("security",pageNumber+1)?.takeIf { it.visible }?.let { e -> security?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
        layout.element("signatureGraphic",pageNumber+1)?.takeIf { it.visible }?.let { e -> signature?.let { drawImage(c,canvas,it,e.x,e.y,e.width,e.height) } }
    }
    runCatching {
        val matrix=QRCodeWriter().encode("urn:owd:document:"+number,BarcodeFormat.QR_CODE,72,72)
        val qr=android.graphics.Bitmap.createBitmap(72,72,android.graphics.Bitmap.Config.ARGB_8888)
        for(y in 0 until 72) for(x in 0 until 72) qr.setPixel(x,y,if(matrix[x,y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        layout.element("qr",pageNumber+1)?.takeIf { it.visible }?.let { e ->
            val scale=minOf(e.width/qr.width,e.height/qr.height)
            val width=qr.width*scale
            val height=qr.height*scale
            val target=android.graphics.RectF(e.x+(e.width-width)/2f,e.y+(e.height-height)/2f,e.x+(e.width+width)/2f,e.y+(e.height+height)/2f)
            canvas.drawBitmap(qr,null,target,null)
        }
        qr.recycle()
    }
    p.textSize=7.2f;p.color=android.graphics.Color.GRAY
    val footer="Dokument wygenerowany w edytorze OWD · dane i umocowanie wystawcy wymagają weryfikacji"
    layout.element("footer",pageNumber+1)?.takeIf { it.visible }?.let { e ->
        canvas.drawText(footer.take(100),e.x,e.y+10f,p)
        canvas.drawText("Grafika pieczęci i wzór podpisu nie stanowią podpisu elektronicznego.",e.x,e.y+24f,p)
        canvas.drawText("Strona "+(pageNumber+1)+" z "+bodyPages.size,e.x+e.width-70f,e.y+10f,p)
    }
    // Render after every configurable layer, even when the template footer is hidden.
    val disclosurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, 595f, 30f, disclosurePaint)
    disclosurePaint.color = android.graphics.Color.BLACK
    disclosurePaint.typeface = Typeface.DEFAULT_BOLD
    disclosurePaint.textSize = 9f
    disclosurePaint.textAlign = Paint.Align.CENTER
    //canvas.drawText(pl.gov.obywatel.android.DocumentProvenance.LOCAL_PDF_NOTICE, 297.5f, 11f, disclosurePaint)
    disclosurePaint.typeface = Typeface.DEFAULT
    //canvas.drawText(pl.gov.obywatel.android.DocumentProvenance.LOCAL_QR_NOTICE, 297.5f, 24f, disclosurePaint)
    pdf.finishPage(page)
    }
    val out=java.io.ByteArrayOutputStream();pdf.writeTo(out);pdf.close();return out.toByteArray()
}
private fun paginateDocumentBody(text:String, layout:DocumentLayout):List<String> {
    val first = layout.element("body",1) ?: DocumentLayout.defaults().first { it.id=="body" }
    val measure = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=first.fontSize }
    val lineHeight = (measure.fontMetrics.descent-measure.fontMetrics.ascent+measure.fontMetrics.leading).coerceAtLeast(1f)
    val visualLines = mutableListOf<String>()
    text.split("\\n").forEach { paragraph ->
        if (paragraph.isEmpty()) {
            visualLines.add("")
        } else {
            var line = ""
            paragraph.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { word ->
                val candidate = if(line.isEmpty()) word else "$line $word"
                if (measure.measureText(candidate) <= first.width) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) visualLines.add(line)
                    if (measure.measureText(word) <= first.width) {
                        line = word
                    } else {
                        var remainder = word
                        while (remainder.isNotEmpty()) {
                            val count = measure.breakText(remainder, true, first.width, null).coerceAtLeast(1)
                            visualLines.add(remainder.substring(0,count))
                            remainder = remainder.substring(count)
                        }
                        line = ""
                    }
                }
            }
            if(line.isNotEmpty()) visualLines.add(line)
        }
    }
    val pages = mutableListOf<String>()
    var offset = 0
    var page = 1
    while (offset < visualLines.size || page <= layout.pageCount) {
        val area = layout.element("body",page) ?: first
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=area.fontSize }
        val height = (paint.fontMetrics.descent-paint.fontMetrics.ascent+paint.fontMetrics.leading).coerceAtLeast(1f)
        val capacity = (area.height/height).toInt().coerceAtLeast(1)
        val end = minOf(visualLines.size,offset+capacity)
        pages.add(if(offset < end) visualLines.subList(offset,end).joinToString("\\n") else "")
        offset=end
        page++
        if(page>100) break
    }
    return pages.ifEmpty { listOf("") }
}
private fun drawLines(canvas:android.graphics.Canvas,text:String,x:Float,start:Float,width:Float,p:Paint){
    val lineHeight=(p.fontMetrics.descent-p.fontMetrics.ascent+p.fontMetrics.leading).coerceAtLeast(1f)
    var y=start
    text.split("\\n").forEach { paragraph ->
        if(paragraph.isEmpty()) {
            y+=lineHeight
        } else {
            var line=""
            paragraph.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { word ->
                val candidate=if(line.isEmpty()) word else "$line $word"
                if(p.measureText(candidate)<=width) {
                    line=candidate
                } else {
                    if(line.isNotEmpty()) { canvas.drawText(line,x,y,p); y+=lineHeight }
                    if(p.measureText(word)<=width) line=word
                    else {
                        var remainder=word
                        while(remainder.isNotEmpty()) {
                            val count=p.breakText(remainder,true,width,null).coerceAtLeast(1)
                            canvas.drawText(remainder.substring(0,count),x,y,p)
                            y+=lineHeight
                            remainder=remainder.substring(count)
                        }
                        line=""
                    }
                }
            }
            if(line.isNotEmpty()) { canvas.drawText(line,x,y,p); y+=lineHeight }
        }
    }
}
private fun drawImage(c:Context,canvas:android.graphics.Canvas,a:BrandAsset,x:Float,y:Float,w:Float,h:Float){
    if(a.mime !in listOf("image/png","image/jpeg","image/webp","image/svg+xml"))return
    val b=pl.gov.obywatel.android.DocumentBrandStore.preview(c,a.id)?:return
    val s=minOf(w/b.width,h/b.height);val dw=b.width*s;val dh=b.height*s
    canvas.drawBitmap(b,null,android.graphics.RectF(x+(w-dw)/2,y+(h-dh)/2,x+(w+dw)/2,y+(h+dh)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG));b.recycle()
}

private class PdfBytesPrintAdapter(private val jobName:String, private val pdfBytes:ByteArray):PrintDocumentAdapter() {
    override fun onLayout(oldAttributes:PrintAttributes?,newAttributes:PrintAttributes?,cancellationSignal:CancellationSignal,callback:LayoutResultCallback,extras:Bundle?) {
        if(cancellationSignal.isCanceled){callback.onLayoutCancelled();return}
        val info=PrintDocumentInfo.Builder(jobName+".pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build()
        callback.onLayoutFinished(info,true)
    }
    override fun onWrite(pages:Array<out PageRange>,destination:ParcelFileDescriptor,cancellationSignal:CancellationSignal,callback:WriteResultCallback) {
        try {
            if(cancellationSignal.isCanceled){callback.onWriteCancelled();return}
            FileOutputStream(destination.fileDescriptor).use { it.write(pdfBytes);it.flush() }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch(failure:Exception) { callback.onWriteFailed(failure.message ?: "Błąd drukowania PDF") }
        finally { runCatching { destination.close() } }
    }
}

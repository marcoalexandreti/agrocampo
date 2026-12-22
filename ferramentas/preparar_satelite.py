"""Converte um GeoTIFF local em pacote AgroCampo de imagem offline.
Requisitos: Python 3.9+ e GDAL (gdalwarp, gdal_translate, gdalinfo no PATH).
Ex.: python preparar_satelite.py imagem.tif imagem_agrocampo.json --credito "Copernicus Sentinel 2, data ..."
"""
import argparse, base64, json, math, pathlib, subprocess, tempfile
p=argparse.ArgumentParser(description=__doc__)
p.add_argument("entrada",type=pathlib.Path)
p.add_argument("saida",type=pathlib.Path)
p.add_argument("--credito",required=True)
p.add_argument("--max-pixels",type=int,default=3000)
a=p.parse_args()
if not a.entrada.is_file() or not 64<=a.max_pixels<=6000:
    p.error("Arquivo inválido ou dimensão máxima fora de 64–6000.")
def run(*args):
    return subprocess.run(args,check=True,capture_output=True,text=True).stdout
def inverse(x,y):
    return [math.degrees(x/6378137),math.degrees(2*math.atan(math.exp(y/6378137))-math.pi/2)]
with tempfile.TemporaryDirectory() as td:
    tmp=pathlib.Path(td)
    tif=tmp/"map.tif"; png=tmp/"map.png"
    run("gdalwarp","-t_srs","EPSG:3857","-r","bilinear","-dstalpha",str(a.entrada),str(tif))
    info=json.loads(run("gdalinfo","-json",str(tif)))
    size=info["size"]; ratio=min(1,a.max_pixels/max(size)); w,h=[max(1,round(v*ratio)) for v in size]
    # Input must be a rendered RGB/RGBA image, rather than raw multispectral bands.
    bands=info.get("bands",[])
    if len(bands) not in (3,4) or any(b.get("type")!="Byte" for b in bands):
        raise SystemExit("Renderize primeiro uma composição RGB Byte (QGIS > exportar imagem georreferenciada).")
    run("gdal_translate","-of","PNG","-outsize",str(w),str(h),str(tif),str(png))
    c=info["cornerCoordinates"]; bounds=inverse(*c["lowerLeft"])+inverse(*c["upperRight"])
    obj={"version":1,"projection":"EPSG:3857","bounds":bounds,"credit":a.credito,"image":"data:image/png;base64,"+base64.b64encode(png.read_bytes()).decode()}
    a.saida.write_text(json.dumps(obj,ensure_ascii=False,separators=(",",":")),encoding="utf-8")
    print(f"Pacote criado: {a.saida} ({w} × {h} px). Importe na aba Mapa / Plantio.")

"""Build the on-device classifier: GantMan nsfw_model (MIT) MobileNetV2 224 -> TFLite fp16.

Usage: python -I tools/convert_model.py <workdir> <out.tflite>
Needs: tensorflow (CPU is enough). Downloads release 1.1.0 once into <workdir>.
Output tensor order is the model's: [drawings, hentai, neutral, porn, sexy].
"""
import glob, os, sys, urllib.request, zipfile

URL = "https://github.com/GantMan/nsfw_model/releases/download/1.1.0/nsfw_mobilenet_v2_140_224.zip"

def main(work, out):
    import tensorflow as tf
    os.makedirs(work, exist_ok=True)
    zpath = os.path.join(work, "model.zip")
    if not os.path.exists(zpath):
        urllib.request.urlretrieve(URL, zpath)
    with zipfile.ZipFile(zpath) as z:
        z.extractall(work)
    h5 = glob.glob(os.path.join(work, "**", "*.h5"), recursive=True)
    saved = [os.path.dirname(p) for p in glob.glob(os.path.join(work, "**", "saved_model.pb"), recursive=True)]
    if saved:
        conv = tf.lite.TFLiteConverter.from_saved_model(saved[0])
    else:
        model = tf.keras.models.load_model(h5[0], compile=False, custom_objects={"KerasLayer": __import__("tensorflow_hub").KerasLayer} if "tensorflow_hub" in sys.modules else None)
        conv = tf.lite.TFLiteConverter.from_keras_model(model)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    conv.target_spec.supported_types = [tf.float16]
    data = conv.convert()
    with open(out, "wb") as f:
        f.write(data)
    interp = tf.lite.Interpreter(model_content=data); interp.allocate_tensors()
    print("input", interp.get_input_details()[0]["shape"], "output", interp.get_output_details()[0]["shape"], "bytes", len(data))

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])

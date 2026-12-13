// Only used when CI adds the ONNX Runtime link settings (iosApp/ort.xcconfig, AI_CHECK_ORT).
#if __has_include("onnxruntime_c_api.h")
#include "onnxruntime_c_api.h"
#endif

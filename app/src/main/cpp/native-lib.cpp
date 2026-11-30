#include <jni.h>
#include <string>
#include <algorithm>
#include <cctype>

// Lightweight native command intent classifier.
// Wake-word recognition itself is NOT implemented here; Android's speech
// recognition service currently supplies recognized text to this classifier.
extern "C"
JNIEXPORT jint JNICALL
Java_com_awaazsaathi_AssistantService_classifyCommand(
        JNIEnv* env, jclass, jstring input) {
    const char* raw = env->GetStringUTFChars(input, nullptr);
    std::string text(raw ? raw : "");
    env->ReleaseStringUTFChars(input, raw);

    std::transform(text.begin(), text.end(), text.begin(),
                   [](unsigned char c) { return static_cast<char>(std::tolower(c)); });

    if (text.find("open youtube") != std::string::npos) return 1;
    if (text.find("search") != std::string::npos ||
        text.find("google") != std::string::npos) return 2;
    if (text.find("time") != std::string::npos) return 3;
    if (text.find("date") != std::string::npos ||
        text.find("today") != std::string::npos) return 4;
    if (text.find("pause listening") != std::string::npos) return 5;
    if (text.find("resume") != std::string::npos ||
        text.find("continue") != std::string::npos) return 6;
    if (text.find("stop assistant") != std::string::npos ||
        text.find("stop listening") != std::string::npos) return 7;
    return 0;
}

cmake_minimum_required(VERSION 3.22)
project(my_scribe C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Inference is unusably slow without optimization, so the debug app gets an optimized engine as well.
set(CMAKE_BUILD_TYPE Release)

# whisper.cpp (third_party/whisper.cpp, see its README) with ggml's CPU backend only. ggml builds one CPU
# backend per Android ARM feature level (NEON baseline, dot product, FP16, int8 matmul, SVE/SME) as a
# loadable module and picks the best one the phone supports at runtime.
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)
set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_CCACHE OFF CACHE BOOL "" FORCE)
set(GGML_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(GGML_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(WHISPER_ALL_WARNINGS OFF CACHE BOOL "" FORCE)

# The CPU backends are MODULE libraries written to the runtime output directory; keep them next to the
# shared libraries so the APK packages them.
set(CMAKE_RUNTIME_OUTPUT_DIRECTORY ${CMAKE_LIBRARY_OUTPUT_DIRECTORY})

add_subdirectory(third_party/whisper.cpp)

add_library(myscribe SHARED whisper_jni.cpp)
target_link_libraries(myscribe PRIVATE whisper ggml log)
target_compile_options(myscribe PRIVATE -Wall -Wextra)

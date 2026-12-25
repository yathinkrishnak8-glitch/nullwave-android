cmake_minimum_required(VERSION 3.22.1)
project(nullwave_llama LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(LLAMA_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/llama.cpp")
if(EXISTS "${LLAMA_DIR}/CMakeLists.txt")
    set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
    add_subdirectory("${LLAMA_DIR}" llama_build EXCLUDE_FROM_ALL)

    add_library(nullwave_llama SHARED llama_jni.cpp)
    target_include_directories(nullwave_llama PRIVATE
        "${LLAMA_DIR}/include"
        "${LLAMA_DIR}/ggml/include"
    )
    target_link_libraries(nullwave_llama PRIVATE llama ggml log android)
else()
    message(STATUS "llama.cpp sources not found under third_party/llama.cpp; skipping native library.")
endif()

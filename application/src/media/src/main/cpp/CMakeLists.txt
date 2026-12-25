# SPDX-FileCopyrightText: 2026 Mudlej
# SPDX-License-Identifier: GPL-3.0-or-later

cmake_minimum_required(VERSION 3.22.1)
project(gallerywebp C CXX)

if(NOT DEFINED GALLERY_LIBWEBP_SOURCE OR NOT EXISTS "${GALLERY_LIBWEBP_SOURCE}/src/webp/demux.h")
  message(FATAL_ERROR "GALLERY_LIBWEBP_SOURCE must name the verified libwebp 1.6.0 tree (just libwebp-prepare)")
endif()

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
string(APPEND CMAKE_C_FLAGS_DEBUG " -O2")
string(APPEND CMAKE_CXX_FLAGS_DEBUG " -O2")

add_compile_options(
  "-ffile-prefix-map=${GALLERY_LIBWEBP_SOURCE}=/usr/src/libwebp-1.6.0"
  "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=/usr/src/gallerywebp"
  "-ffile-prefix-map=${CMAKE_BINARY_DIR}=/usr/obj/gallerywebp"
  "-ffile-prefix-map=${ANDROID_NDK}=/usr/src/ndk"
  "$<$<NOT:$<CONFIG:Debug>>:-g0>"
)

foreach(option IN ITEMS WEBP_BUILD_ANIM_UTILS WEBP_BUILD_CWEBP WEBP_BUILD_DWEBP WEBP_BUILD_GIF2WEBP WEBP_BUILD_IMG2WEBP
    WEBP_BUILD_VWEBP WEBP_BUILD_WEBPINFO WEBP_BUILD_LIBWEBPMUX WEBP_BUILD_WEBPMUX WEBP_BUILD_EXTRAS WEBP_BUILD_WEBP_JS
    WEBP_BUILD_FUZZTEST BUILD_SHARED_LIBS)
  set(${option} OFF CACHE BOOL "" FORCE)
endforeach()
add_subdirectory("${GALLERY_LIBWEBP_SOURCE}" "${CMAKE_BINARY_DIR}/libwebp-1.6.0" EXCLUDE_FROM_ALL)

add_library(gallerywebp SHARED gallery_webp_jni.cpp)
target_include_directories(gallerywebp PRIVATE "${GALLERY_LIBWEBP_SOURCE}/src")
target_compile_options(gallerywebp PRIVATE -fno-exceptions -fno-rtti -fvisibility=hidden -Wall -Wextra -Werror)
target_link_libraries(gallerywebp PRIVATE webpdemux webp)
target_link_options(gallerywebp PRIVATE
  "-Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/gallerywebp.map"
  -Wl,--exclude-libs,ALL
  -Wl,--gc-sections
  -Wl,--as-needed
  -Wl,-z,max-page-size=16384
  -Wl,-z,common-page-size=16384
  -Wl,-z,relro
  -Wl,-z,now
)
set_target_properties(gallerywebp PROPERTIES LINK_DEPENDS "${CMAKE_CURRENT_SOURCE_DIR}/gallerywebp.map")

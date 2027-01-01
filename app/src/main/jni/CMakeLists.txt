cmake_minimum_required(VERSION 3.4.1)

set(ANDROID_STL c++_static)

# Include directories
include_directories(
    ${CMAKE_CURRENT_SOURCE_DIR}/ogg/include
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/include
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/silk
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/silk/fixed
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/include
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/src
)

# Compiler definitions
add_definitions(
    -D_GNU_SOURCE
    -D_LARGEFILE_SOURCE=1
    -D_FILE_OFFSET_BITS=64
    -DOPUS_BUILD=1
    -DFIXED_POINT=1
    -DUSE_ALLOCA=1
    -DHAVE_LRINT=1
    -DHAVE_LRINTF=1
    -DOP_DISABLE_HTTP=1
    -DHAVE_LIBOPUSFILE=1
)

set(OGG_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/ogg/src/bitwise.c
    ${CMAKE_CURRENT_SOURCE_DIR}/ogg/src/framing.c
)

set(OPUS_CORE_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_decoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_encoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/analysis.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/mlp.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/mlp_data.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/extensions.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_multistream.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_multistream_encoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_multistream_decoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/repacketizer.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_projection_encoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/opus_projection_decoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/src/mapping_matrix.c
)

set(CELT_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/bands.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/celt.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/celt_encoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/celt_decoder.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/cwrs.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/entcode.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/entdec.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/entenc.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/kiss_fft.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/laplace.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/mathops.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/mdct.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/mdct_pfa.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/modes.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/pitch.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/celt_lpc.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/quant_bands.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/rate.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/vq.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/celt/celt_tx_tables.c
)

file(GLOB SILK_COMMON_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/silk/*.c
)

file(GLOB SILK_FIXED_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/opus/silk/fixed/*.c
)

set(OPUSFILE_SOURCES
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/src/info.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/src/internal.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/src/opusfile.c
    ${CMAKE_CURRENT_SOURCE_DIR}/opusfile/src/stream.c
)

add_library(
    opus_edisound
    SHARED
    opus_bridge.c
    ${OGG_SOURCES}
    ${OPUS_CORE_SOURCES}
    ${CELT_SOURCES}
    ${SILK_COMMON_SOURCES}
    ${SILK_FIXED_SOURCES}
    ${OPUSFILE_SOURCES}
)

find_library(log-lib log)

target_link_libraries(
    opus_edisound
    ${log-lib}
    android
    m
)

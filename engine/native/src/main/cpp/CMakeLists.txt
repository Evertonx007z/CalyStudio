cmake_minimum_required(VERSION 3.22.1)
project(caly_native LANGUAGES CXX)

add_library(
    caly_native
    SHARED
    caly_native.cpp
)

target_compile_features(caly_native PRIVATE cxx_std_20)
target_compile_options(caly_native PRIVATE -O3 -ffast-math -fvisibility=hidden)

find_library(log-lib log)
target_link_libraries(caly_native ${log-lib})

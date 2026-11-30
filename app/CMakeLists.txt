cmake_minimum_required(VERSION 3.22.1)

project("animo")

add_library(
        animo-core
        SHARED
        src/main/cpp/animo.cpp
        src/main/cpp/animo-jni.cpp
)

find_library(log-lib log)

target_link_libraries(
        animo-core
        ${log-lib}
)

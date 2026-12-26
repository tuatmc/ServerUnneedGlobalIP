/* Preloaded into the games so that they reach each other on 127.0.0.1 through made-up global addresses. No privilege
 * is needed. UDP to one of the addresses goes to 127.0.0.1. A packet from SUG_PORT seems to come from the server and
 * any other packet from the client, except those of the STUN servers. */
#define _GNU_SOURCE
#include <arpa/inet.h>
#include <dlfcn.h>
#include <netinet/in.h>
#include <string.h>
#include <sys/socket.h>

/* Returns the IPv4 address of a socket address and sets its port, or returns NULL if it is not IPv4. */
static uint32_t *ipv4(struct sockaddr *address, in_port_t *port) {
    if (address == NULL) return NULL;
    if (address->sa_family == AF_INET) {
        struct sockaddr_in *v4 = (struct sockaddr_in *) address;
        *port = ntohs(v4->sin_port);
        return &v4->sin_addr.s_addr;
    }
    struct sockaddr_in6 *v6 = (struct sockaddr_in6 *) address;
    if (address->sa_family != AF_INET6 || !IN6_IS_ADDR_V4MAPPED(&v6->sin6_addr)) return NULL;
    *port = ntohs(v6->sin6_port);
    return &v6->sin6_addr.s6_addr32[3];
}

static int is_udp(int socket) {
    int type = 0;
    socklen_t length = sizeof type;
    return getsockopt(socket, SOL_SOCKET, SO_TYPE, &type, &length) == 0 && type == SOCK_DGRAM;
}

/* Copies a destination, with 127.0.0.1 in place of a global address. */
static struct sockaddr *loopback(const struct sockaddr *to, socklen_t length, struct sockaddr_storage *copy) {
    in_port_t port;
    memcpy(copy, to, length);
    uint32_t *ip = ipv4((struct sockaddr *) copy, &port);
    if (ip && (*ip == inet_addr(SERVER_ADDRESS) || *ip == inet_addr(CLIENT_ADDRESS))) *ip = htonl(INADDR_LOOPBACK);
    return (struct sockaddr *) copy;
}

int connect(int socket, const struct sockaddr *to, socklen_t length) {
    static int (*real)(int, const struct sockaddr *, socklen_t);
    if (!real) real = dlsym(RTLD_NEXT, "connect");
    struct sockaddr_storage copy;
    return real(socket, is_udp(socket) ? loopback(to, length, &copy) : to, length);
}

ssize_t sendto(int socket, const void *data, size_t size, int flags, const struct sockaddr *to, socklen_t length) {
    static ssize_t (*real)(int, const void *, size_t, int, const struct sockaddr *, socklen_t);
    if (!real) real = dlsym(RTLD_NEXT, "sendto");
    struct sockaddr_storage copy;
    return real(socket, data, size, flags, to && is_udp(socket) ? loopback(to, length, &copy) : to, length);
}

ssize_t recvfrom(int socket, void *data, size_t size, int flags, struct sockaddr *from, socklen_t *length) {
    static ssize_t (*real)(int, void *, size_t, int, struct sockaddr *, socklen_t *);
    if (!real) real = dlsym(RTLD_NEXT, "recvfrom");
    ssize_t received = real(socket, data, size, flags, from, length);
    in_port_t port;
    uint32_t *ip = received < 0 ? NULL : ipv4(from, &port);
    if (!ip || *ip != htonl(INADDR_LOOPBACK) || !is_udp(socket)) return received;
    if (port == STUN_PORT_1 || port == STUN_PORT_2) return received;
    *ip = inet_addr(port == SUG_PORT ? SERVER_ADDRESS : CLIENT_ADDRESS);
    return received;
}

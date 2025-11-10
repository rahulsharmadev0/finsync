deep observe the current implementation, and stricly look that best practices are not compompromized.
 
 repository, service and contorller do only it work and always follow SOLID principles.
 
 in service layer have acces of repositories, a if a service nead a data from different tabels/repository, so it can use multiple repository in a service.


TODO IN ATM:

InBound Service which handle Card Network gRPC Request
    - withdrawal transaction request
    - deposit transaction request
    - transfer transaction request


Handle Reqeust at Card Network which initiate from Banking Site:
    - Card Issued
    - Expiry Update of Card

IN Cart Network what need to handle dynamicly:
    - dynaminc banking gRPC Client Configuration